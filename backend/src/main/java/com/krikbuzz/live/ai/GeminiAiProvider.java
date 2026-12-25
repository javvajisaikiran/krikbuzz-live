package com.krikbuzz.live.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Component
public class GeminiAiProvider implements AiProvider {
    private static final Logger log = LoggerFactory.getLogger(GeminiAiProvider.class);
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;
    private final String apiKey;
    private final String model;
    private final String baseUrl;
    private final int timeoutMs;
    private final int maxRetries;
    private final String fallbackProvider;
    private final String fallbackApiKey;
    private final String fallbackModel;

    public GeminiAiProvider(
            ObjectMapper objectMapper,
            @Value("${krikbuzz.ai.gemini-api-key:}") String apiKey,
            @Value("${krikbuzz.ai.gemini-model:gemini-2.0-flash}") String model,
            @Value("${krikbuzz.ai.gemini-base-url:https://generativelanguage.googleapis.com/v1beta}") String baseUrl,
            @Value("${krikbuzz.ai.timeout-ms:8000}") int timeoutMs,
            @Value("${krikbuzz.ai.max-retries:2}") int maxRetries,
            @Value("${krikbuzz.ai.fallback-provider:}") String fallbackProvider,
            @Value("${krikbuzz.ai.fallback-api-key:}") String fallbackApiKey,
            @Value("${krikbuzz.ai.fallback-model:}") String fallbackModel) {
        this.objectMapper = objectMapper;
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.model = model == null || model.isBlank() ? "gemini-2.0-flash" : model.trim();
        this.baseUrl = baseUrl == null || baseUrl.isBlank() ? "https://generativelanguage.googleapis.com/v1beta" : baseUrl.trim().replaceAll("/+$", "");
        this.timeoutMs = Math.max(1000, timeoutMs);
        this.maxRetries = Math.max(0, Math.min(3, maxRetries));
        this.fallbackProvider = fallbackProvider == null ? "" : fallbackProvider.trim().toLowerCase();
        this.fallbackApiKey = fallbackApiKey == null ? "" : fallbackApiKey.trim();
        this.fallbackModel = fallbackModel == null ? "" : fallbackModel.trim();
        this.httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofMillis(Math.min(5000, this.timeoutMs))).build();
    }

    @Override public boolean isConfigured() { return !apiKey.isEmpty() || (!fallbackProvider.isEmpty() && !fallbackApiKey.isEmpty()); }
    @Override public String providerName() {
        if (!apiKey.isEmpty()) return "gemini:" + model;
        if (!fallbackProvider.isEmpty() && !fallbackApiKey.isEmpty()) return fallbackProvider + ":" + fallbackModel;
        return "none";
    }

    @Override
    public Optional<String> generateText(String systemPrompt, String userPrompt, double temperature) {
        if (!apiKey.isEmpty()) {
            Optional<String> r = callGemini(systemPrompt, userPrompt, temperature);
            if (r.isPresent()) return r;
        }
        if (!fallbackProvider.isEmpty() && !fallbackApiKey.isEmpty()) return callFallback(systemPrompt, userPrompt, temperature);
        return Optional.empty();
    }

    private Optional<String> callGemini(String systemPrompt, String userPrompt, double temperature) {
        String endpoint = baseUrl + "/models/" + model + ":generateContent";
        String body;
        try {
            body = objectMapper.writeValueAsString(Map.of(
                    "systemInstruction", Map.of("parts", List.of(Map.of("text", systemPrompt))),
                    "contents", List.of(Map.of("role", "user", "parts", List.of(Map.of("text", userPrompt)))),
                    "generationConfig", Map.of("temperature", temperature, "maxOutputTokens", 300)));
        } catch (Exception e) { return Optional.empty(); }

        for (int i = 0; i <= maxRetries; i++) {
            try {
                HttpRequest req = HttpRequest.newBuilder().uri(URI.create(endpoint))
                        .timeout(Duration.ofMillis(timeoutMs))
                        .header("Content-Type", "application/json")
                        .header("x-goog-api-key", apiKey)
                        .POST(HttpRequest.BodyPublishers.ofString(body)).build();
                HttpResponse<String> res = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
                if (res.statusCode() == 200) {
                    JsonNode text = objectMapper.readTree(res.body()).path("candidates").path(0).path("content").path("parts").path(0).path("text");
                    return text.isMissingNode() || text.asText().isBlank() ? Optional.empty() : Optional.of(text.asText().trim());
                }
                if ((res.statusCode() == 429 || res.statusCode() >= 500) && i < maxRetries) {
                    Thread.sleep(300L * (i + 1)); continue;
                }
                log.warn("Gemini API returned HTTP {}", res.statusCode());
                return Optional.empty();
            } catch (InterruptedException ie) { Thread.currentThread().interrupt(); return Optional.empty(); }
            catch (Exception ex) { if (i >= maxRetries) return Optional.empty(); }
        }
        return Optional.empty();
    }

    private Optional<String> callFallback(String systemPrompt, String userPrompt, double temperature) {
        String endpoint = switch (fallbackProvider) {
            case "groq" -> "https://api.groq.com/openai/v1/chat/completions";
            case "openrouter" -> "https://openrouter.ai/api/v1/chat/completions";
            default -> "";
        };
        if (endpoint.isEmpty()) return Optional.empty();
        String chosen = fallbackModel.isEmpty() ? (fallbackProvider.equals("groq") ? "llama-3.1-8b-instant" : "google/gemini-2.0-flash-001") : fallbackModel;
        try {
            String body = objectMapper.writeValueAsString(Map.of(
                    "model", chosen, "temperature", temperature, "max_tokens", 300,
                    "messages", List.of(Map.of("role", "system", "content", systemPrompt), Map.of("role", "user", "content", userPrompt))));
            HttpRequest req = HttpRequest.newBuilder().uri(URI.create(endpoint))
                    .timeout(Duration.ofMillis(timeoutMs))
                    .header("Content-Type", "application/json")
                    .header("Authorization", "Bearer " + fallbackApiKey)
                    .POST(HttpRequest.BodyPublishers.ofString(body)).build();
            HttpResponse<String> res = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
            if (res.statusCode() == 200) {
                JsonNode text = objectMapper.readTree(res.body()).path("choices").path(0).path("message").path("content");
                return text.isMissingNode() || text.asText().isBlank() ? Optional.empty() : Optional.of(text.asText().trim());
            }
        } catch (Exception ex) { log.warn("Fallback AI failed: {}", ex.getClass().getSimpleName()); }
        return Optional.empty();
    }
}
