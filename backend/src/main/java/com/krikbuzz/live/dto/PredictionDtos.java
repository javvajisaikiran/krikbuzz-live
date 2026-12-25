package com.krikbuzz.live.dto;

import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.List;

public final class PredictionDtos {
    private PredictionDtos() {}
    public record PredictionRequest(
            @NotNull @Min(1) Long innings,
            @NotNull @Min(1) Integer over,
            @NotBlank @Pattern(regexp = "^(0-5|6-10|11\\+)$", message = "Bucket must be one of: 0-5, 6-10, 11+") String bucket) {}
    public record PredictionDto(
            Long id, Long userId, String userName, String matchId, long innings, int over,
            String bucket, Integer actualRuns, Integer points, String status, Instant createdAt, Instant scoredAt) {}
    public record PredictionStatusDto(
            String matchId, long currentInnings, int currentOver, int nextOver, boolean nextOverOpen,
            boolean currentOverStarted, int currentOverRuns, int currentOverLegalBalls,
            PredictionDto userNextPrediction, List<PredictionDto> history) {}
    public record LeaderboardEntryDto(
            int rank, Long userId, String name, int totalPoints, int correctPredictions,
            int adjacentPredictions, int totalPredictions, double accuracy, boolean currentUser) {}
    public record LeaderboardResponse(String matchId, List<LeaderboardEntryDto> leaderboard, LeaderboardEntryDto currentUser) {}
}
