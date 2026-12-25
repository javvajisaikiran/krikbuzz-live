package com.krikbuzz.live.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;

public final class ChatDtos {
    private ChatDtos() {}
    public record ChatRequest(@NotBlank(message = "Message cannot be empty") @Size(max = 300) String text) {}
    public record ChatMessageDto(Long id, Long userId, String userName, String matchId, String text, Instant createdAt) {}
    public record ChatHistoryResponse(List<ChatMessageDto> messages) {}
    public record ModerationResult(boolean allowed, String reason) {}
}
