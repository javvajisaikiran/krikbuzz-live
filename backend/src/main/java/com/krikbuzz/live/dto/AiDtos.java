package com.krikbuzz.live.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;

public final class AiDtos {
    private AiDtos() {}
    public record AskRequest(@NotBlank @Size(max = 400) String question) {}
    public record AskResponse(String answer, String source, boolean grounded, long matchSeq, long innings) {}
    public record InningsSummaryDto(
            String matchId, long innings, int inningsNumber, String summary,
            List<String> highlights, String topBatter, String topBowler, Instant createdAt) {}
}
