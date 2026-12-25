package com.krikbuzz.live.ai;

import java.util.Optional;

public interface AiProvider {
    boolean isConfigured();
    String providerName();
    Optional<String> generateText(String systemPrompt, String userPrompt, double temperature);
}
