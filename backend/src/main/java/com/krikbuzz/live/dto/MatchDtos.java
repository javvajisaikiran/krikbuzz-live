package com.krikbuzz.live.dto;

import java.time.Instant;
import java.util.List;

public final class MatchDtos {
    private MatchDtos() {}
    public record TeamDto(Long id, String name, String shortName, String logoRef, String primaryColor) {}
    public record ScoreSummaryDto(
            long inningsId, int inningsNumber, int matchCycle, String battingTeam, String battingTeamShort,
            String bowlingTeam, String bowlingTeamShort, int runs, int wickets, int legalBalls, String overs,
            double currentRunRate, Double requiredRunRate, Integer target, int ballsRemaining, int extrasTotal, String status) {}
    public record MatchSummaryDto(
            String id, String title, TeamDto teamA, TeamDto teamB, String status, int currentCycle,
            int currentInningsNumber, long currentInningsId, long lastSeq, int oversPerInnings,
            boolean simulated, String resultSummary, ScoreSummaryDto currentScore, Instant updatedAt) {}
    public record BallEventDto(
            String type, long seq, String matchId, long innings, int inningsNumber, int matchCycle,
            int over, int ballNumber, String overDisplay, int runs, int batterRuns, int extraRuns,
            String extraType, boolean wicket, String wicketType, String dismissedPlayer, boolean legal,
            String striker, String nonStriker, String bowler, String commentary, String commentarySource,
            String commentaryStatus, ScoreSummaryDto score, long serverTimestampMs, String createdAt) {}
    public record BallsResponse(List<BallEventDto> balls) {}
    public record BattingRowDto(String player, int runs, int balls, int fours, int sixes, double strikeRate, String dismissal, boolean batting) {}
    public record BowlingRowDto(String player, int legalBalls, String overs, int maidens, int runs, int wickets, double economy, int wides, int noBalls) {}
    public record FallOfWicketDto(int wicketNumber, String player, int teamRuns, String overDisplay) {}
    public record PartnershipDto(String batter1, String batter2, int runs, int balls, boolean active) {}
    public record ExtrasDto(int total, int wides, int noBalls, int byes, int legByes) {}
    public record InningsScorecardDto(
            long inningsId, int inningsNumber, int matchCycle, String battingTeam, String battingTeamShort,
            String bowlingTeam, String bowlingTeamShort, int totalRuns, int wickets, int legalBalls, String overs,
            double currentRunRate, Double requiredRunRate, Integer target, String status, ExtrasDto extras,
            List<BattingRowDto> batting, List<BowlingRowDto> bowling, List<FallOfWicketDto> fallOfWickets,
            List<PartnershipDto> partnerships, List<String> recentBalls) {}
    public record ScorecardResponse(
            String matchId, String title, String status, boolean simulated, String resultSummary, long lastSeq,
            int currentCycle, long currentInningsId, ScoreSummaryDto currentScore,
            List<InningsScorecardDto> innings, List<AiDtos.InningsSummaryDto> summaries) {}
    public record SimulateRequest(String action, Integer balls, Boolean pause, Boolean resume, Boolean nextCycle) {}
}
