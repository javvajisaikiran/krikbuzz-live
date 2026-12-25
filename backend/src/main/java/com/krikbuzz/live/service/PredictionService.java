package com.krikbuzz.live.service;

import com.krikbuzz.live.dto.PredictionDtos.*;
import com.krikbuzz.live.entity.*;
import com.krikbuzz.live.exception.ApiException;
import com.krikbuzz.live.repository.*;
import com.krikbuzz.live.simulator.CricketUtils;
import com.krikbuzz.live.websocket.MatchEventBroadcaster;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.*;

@Service
public class PredictionService {
    private final PredictionRepository predictionRepository;
    private final MatchRepository matchRepository;
    private final InningsRepository inningsRepository;
    private final BallRepository ballRepository;
    private final UserRepository userRepository;
    private final MatchEventBroadcaster broadcaster;

    public PredictionService(PredictionRepository predictionRepository, MatchRepository matchRepository,
                             InningsRepository inningsRepository, BallRepository ballRepository,
                             UserRepository userRepository, MatchEventBroadcaster broadcaster) {
        this.predictionRepository = predictionRepository; this.matchRepository = matchRepository;
        this.inningsRepository = inningsRepository; this.ballRepository = ballRepository;
        this.userRepository = userRepository; this.broadcaster = broadcaster;
    }

    @Transactional
    public PredictionDto submitPrediction(String matchId, Long userId, PredictionRequest req) {
        CricketUtils.bucketIndex(req.bucket());
        MatchEntity match = matchRepository.findByIdForUpdate(matchId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "MATCH_NOT_FOUND", "Match not found"));
        if (!"LIVE".equals(match.getStatus()) || match.getCurrentInningsId() == null)
            throw new ApiException(HttpStatus.CONFLICT, "MATCH_NOT_LIVE", "Predictions are only open during a live match");
        Innings inn = inningsRepository.findById(match.getCurrentInningsId())
                .orElseThrow(() -> new ApiException(HttpStatus.CONFLICT, "INNINGS_NOT_READY", "Active innings not found"));
        if (!"IN_PROGRESS".equals(inn.getStatus()))
            throw new ApiException(HttpStatus.CONFLICT, "INNINGS_COMPLETE", "Current innings is complete");
        long activeId = inn.getId();
        if (req.innings() != activeId)
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_INNINGS", "Predictions must target active innings " + activeId);
        if (ballRepository.existsByMatchIdAndInningsAndOverNumber(matchId, activeId, req.over()))
            throw new ApiException(HttpStatus.CONFLICT, "OVER_LOCKED", "Over " + req.over() + " has already started and is locked");
        int nextOver = computeNextEligibleOver(matchId, inn);
        if (req.over() != nextOver)
            throw new ApiException(req.over() < nextOver ? HttpStatus.CONFLICT : HttpStatus.BAD_REQUEST,
                    req.over() < nextOver ? "OVER_LOCKED" : "INVALID_OVER",
                    "Only upcoming over " + nextOver + " can be predicted");
        if (nextOver > match.getOversPerInnings())
            throw new ApiException(HttpStatus.CONFLICT, "INNINGS_COMPLETE", "No more overs remaining");
        if (predictionRepository.existsByUserIdAndMatchIdAndInningsAndOverNumber(userId, matchId, activeId, req.over()))
            throw new ApiException(HttpStatus.CONFLICT, "DUPLICATE_PREDICTION", "Already predicted over " + req.over());

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "USER_NOT_FOUND", "User not found"));
        Prediction p = new Prediction();
        p.setUser(user); p.setMatchId(matchId); p.setInnings(activeId); p.setOverNumber(req.over());
        p.setBucket(req.bucket()); p.setStatus("PENDING");
        PredictionDto dto = toDto(predictionRepository.save(p));
        broadcaster.broadcastEvent(matchId, "prediction_update", 0L, Map.of("type", "prediction_update", "action", "submitted", "prediction", dto));
        return dto;
    }

    @Transactional(readOnly = true)
    public PredictionStatusDto getPredictionStatus(String matchId, Long userId) {
        MatchEntity match = matchRepository.findById(matchId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "MATCH_NOT_FOUND", "Match not found"));
        if (match.getCurrentInningsId() == null)
            return new PredictionStatusDto(matchId, 0L, 1, 1, false, false, 0, 0, null, List.of());
        Innings inn = inningsRepository.findById(match.getCurrentInningsId()).orElse(null);
        if (inn == null) return new PredictionStatusDto(matchId, 0L, 1, 1, false, false, 0, 0, null, List.of());

        int currentOver = (inn.getLegalBalls() / 6) + 1;
        int currentOverLegal = inn.getLegalBalls() % 6;
        boolean started = ballRepository.existsByMatchIdAndInningsAndOverNumber(matchId, inn.getId(), currentOver);
        int curRuns = ballRepository.findByMatchIdAndInningsAndOverNumberOrderBySeqAsc(matchId, inn.getId(), currentOver)
                .stream().mapToInt(Ball::getTotalRuns).sum();
        int nextOver = computeNextEligibleOver(matchId, inn);
        boolean open = "LIVE".equals(match.getStatus()) && "IN_PROGRESS".equals(inn.getStatus())
                && nextOver <= match.getOversPerInnings()
                && !ballRepository.existsByMatchIdAndInningsAndOverNumber(matchId, inn.getId(), nextOver);
        PredictionDto userNext = userId == null ? null : predictionRepository
                .findByUserIdAndMatchIdAndInningsAndOverNumber(userId, matchId, inn.getId(), nextOver)
                .map(this::toDto).orElse(null);
        List<PredictionDto> history = userId == null ? List.of() : predictionRepository
                .findByMatchIdAndUserIdOrderByCreatedAtDesc(matchId, userId).stream().map(this::toDto).toList();
        return new PredictionStatusDto(matchId, inn.getId(), currentOver, nextOver, open, started, curRuns, currentOverLegal, userNext, history);
    }

    @Transactional
    public void scoreCompletedOver(String matchId, long inningsId, int overNumber) {
        List<Prediction> pending = predictionRepository.findByMatchIdAndInningsAndOverNumberAndStatus(matchId, inningsId, overNumber, "PENDING");
        if (pending.isEmpty()) return;
        int actualRuns = ballRepository.findByMatchIdAndInningsAndOverNumberOrderBySeqAsc(matchId, inningsId, overNumber)
                .stream().mapToInt(Ball::getTotalRuns).sum();
        Instant now = Instant.now();
        for (Prediction p : pending) {
            p.setActualRuns(actualRuns);
            p.setPoints(CricketUtils.scorePrediction(p.getBucket(), actualRuns));
            p.setStatus("SCORED");
            p.setScoredAt(now);
            predictionRepository.save(p);
        }
        LeaderboardResponse lb = getLeaderboard(matchId, null);
        broadcaster.broadcastEvent(matchId, "leaderboard", 0L, Map.of(
                "type", "leaderboard", "matchId", matchId, "over", overNumber,
                "actualRuns", actualRuns, "leaderboard", lb.leaderboard()));
    }

    @Transactional
    public void voidPendingForInnings(String matchId, long inningsId) {
        for (Prediction p : predictionRepository.findByMatchIdAndStatus(matchId, "PENDING")) {
            if (p.getInnings() == inningsId) { p.setStatus("VOID"); p.setPoints(0); p.setScoredAt(Instant.now()); predictionRepository.save(p); }
        }
    }

    @Transactional(readOnly = true)
    public LeaderboardResponse getLeaderboard(String matchId, Long currentUserId) {
        class Stats {
            final Long userId; final String name; int totalPoints, correct, adjacent, total;
            Stats(Long id, String n) { this.userId = id; this.name = n; }
        }
        Map<Long, Stats> byUser = new LinkedHashMap<>();
        for (Prediction p : predictionRepository.findByMatchIdOrderByCreatedAtDesc(matchId)) {
            if ("VOID".equals(p.getStatus())) continue;
            Stats s = byUser.computeIfAbsent(p.getUser().getId(), id -> new Stats(id, p.getUser().getName()));
            if ("SCORED".equals(p.getStatus())) {
                int pts = p.getPoints() == null ? 0 : p.getPoints();
                s.total++; s.totalPoints += pts;
                if (pts == 10) s.correct++; else if (pts == 3) s.adjacent++;
            }
        }
        List<Stats> sorted = new ArrayList<>(byUser.values());
        sorted.sort(Comparator.comparingInt((Stats s) -> s.totalPoints).reversed()
                .thenComparing(Comparator.comparingInt((Stats s) -> s.correct).reversed())
                .thenComparingInt(s -> s.total).thenComparingLong(s -> s.userId));
        List<LeaderboardEntryDto> entries = new ArrayList<>();
        LeaderboardEntryDto cur = null;
        int rank = 1;
        for (Stats s : sorted) {
            boolean isMe = currentUserId != null && currentUserId.equals(s.userId);
            LeaderboardEntryDto e = new LeaderboardEntryDto(rank++, s.userId, s.name, s.totalPoints, s.correct, s.adjacent, s.total,
                    s.total > 0 ? CricketUtils.roundTwoDecimals((s.correct * 100.0) / s.total) : 0.0, isMe);
            entries.add(e); if (isMe) cur = e;
        }
        return new LeaderboardResponse(matchId, entries, cur);
    }

    private int computeNextEligibleOver(String matchId, Innings inn) {
        int cur = (inn.getLegalBalls() / 6) + 1;
        return ballRepository.existsByMatchIdAndInningsAndOverNumber(matchId, inn.getId(), cur) ? cur + 1 : cur;
    }

    private PredictionDto toDto(Prediction p) {
        return new PredictionDto(p.getId(), p.getUser().getId(), p.getUser().getName(), p.getMatchId(),
                p.getInnings(), p.getOverNumber(), p.getBucket(), p.getActualRuns(), p.getPoints(), p.getStatus(), p.getCreatedAt(), p.getScoredAt());
    }
}
