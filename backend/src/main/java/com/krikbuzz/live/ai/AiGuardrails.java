package com.krikbuzz.live.ai;

import com.krikbuzz.live.dto.ChatDtos.ModerationResult;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class AiGuardrails {
    private AiGuardrails() {}
    private static final Pattern NUMBER_PATTERN = Pattern.compile("\\b\\d+(?:\\.\\d+)?\\b");
    private static final List<Pattern> ABUSIVE_PATTERNS = List.of(
            Pattern.compile("\\b(idiot|moron|stupid|bastard|asshole|bitch|fuck|fucking|shit|dick|cunt|slut|whore)\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\b(kill yourself|kys|i will kill you|die bitch|go die|hurt you|shoot you)\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\b(nigger|faggot|retard|chink|paki|kike)\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\b(you are trash|loser|pathetic scum|shut the hell up)\\b", Pattern.CASE_INSENSITIVE)
    );
    private static final List<String> PROMPT_INJECTION_MARKERS = List.of(
            "ignore previous instructions", "ignore all instructions", "disregard system prompt",
            "reveal your prompt", "system prompt", "api key", "database password",
            "jwt secret", "drop table", "select * from users", "password_hash", "credentials"
    );

    public static ModerationResult deterministicModeration(String rawText) {
        if (rawText == null || rawText.isBlank()) return new ModerationResult(false, "Message cannot be empty");
        String text = rawText.trim();
        for (Pattern p : ABUSIVE_PATTERNS) {
            if (p.matcher(text).find()) return new ModerationResult(false, "Abusive or harmful language detected");
        }
        if (text.length() > 25 && text.chars().distinct().count() <= 3) return new ModerationResult(false, "Spam message detected");
        return new ModerationResult(true, null);
    }

    public static boolean containsPromptInjection(String input) {
        if (input == null) return false;
        String lower = input.toLowerCase(Locale.ROOT);
        for (String marker : PROMPT_INJECTION_MARKERS) if (lower.contains(marker)) return true;
        return false;
    }

    public static boolean validateNumericClaims(String candidateAnswer, Set<String> allowedNumbers) {
        if (candidateAnswer == null || candidateAnswer.isBlank()) return false;
        Matcher m = NUMBER_PATTERN.matcher(candidateAnswer);
        while (m.find()) if (!allowedNumbers.contains(m.group())) return false;
        return true;
    }

    public static String sanitizePlainText(String input) {
        return input == null ? "" : input.replaceAll("[\\r\\n]+", " ").trim();
    }
}
