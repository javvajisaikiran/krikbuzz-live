package com.krikbuzz.live.simulator;

import com.krikbuzz.live.ai.AiService;
import com.krikbuzz.live.dto.MatchDtos.BallEventDto;
import com.krikbuzz.live.dto.MatchDtos.SimulateRequest;
import com.krikbuzz.live.entity.*;
import com.krikbuzz.live.exception.ApiException;
import com.krikbuzz.live.repository.*;
import com.krikbuzz.live.service.MatchService;
import com.krikbuzz.live.service.PredictionService;
import com.krikbuzz.live.websocket.MatchEventBroadcaster;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

@Service
public class CricketSimulatorService {
    private static final Logger log = LoggerFactory.getLogger(CricketSimulatorService.class);
    private static final String[] WICKET_TYPES = {"caught", "bowled", "lbw", "caught", "caught", "run out"};

    private final MatchRepository matchRepository;
    private final InningsRepository inningsRepository;
    private final BallRepository ballRepository;
    private final PlayerRepository playerRepository;
    private final MatchService matchService;
    private final PredictionService predictionService;
    private final AiService aiService;
    private final MatchEventBroadcaster broadcaster;
    private final SimulatorLeadershipService leadershipService;
    private final TransactionTemplate txTemplate;
    private final boolean enabled;
    private final String defaultMatchId;
    private final Random random = new Random();
    private final AtomicBoolean paused = new AtomicBoolean(false);
    private final ConcurrentHashMap<Long, RuntimeState> states = new ConcurrentHashMap<>();

    private static class RuntimeState {
        String striker, nonStriker, bowler;
        int nextIdx, lastBowlerIdx;
        final Set<String> out = new HashSet<>();
        final List<String> batLineup, bowlLineup;
        RuntimeState(List<String> bat, List<String> bowl) {
            batLineup = bat; bowlLineup = bowl;
            striker = bat.get(0); nonStriker = bat.get(1); nextIdx = 2;
            lastBowlerIdx = bowl.size() - 1; bowler = bowl.get(lastBowlerIdx);
        }
    }

    public CricketSimulatorService(
            MatchRepository matchRepository, InningsRepository inningsRepository,
            BallRepository ballRepository, PlayerRepository playerRepository,
            MatchService matchService, PredictionService predictionService,
            AiService aiService, MatchEventBroadcaster broadcaster,
            SimulatorLeadershipService leadershipService,
            PlatformTransactionManager txManager,
            @Value("${krikbuzz.simulator.enabled:true}") boolean enabled,
            @Value("${krikbuzz.simulator.match-id:demo}") String defaultMatchId) {
        this.matchRepository = matchRepository; this.inningsRepository = inningsRepository;
        this.ballRepository = ballRepository; this.playerRepository = playerRepository;
        this.matchService = matchService; this.predictionService = predictionService;
        this.aiService = aiService; this.broadcaster = broadcaster;
        this.leadershipService = leadershipService;
        this.txTemplate = new TransactionTemplate(txManager);
        this.enabled = enabled; this.defaultMatchId = defaultMatchId;
    }

    public Map<String, Object> getStatus(String matchId) {
        MatchEntity m = matchRepository.findById(matchId).orElse(null);
        Map<String, Object> s = new LinkedHashMap<>();
        s.put("enabled", enabled); s.put("paused", paused.get());
        s.put("instanceId", leadershipService.getInstanceId());
        s.put("matchId", matchId);
        s.put("connectedClients", broadcaster.getConnectedClientCount(matchId));
        if (m != null) {
            s.put("matchStatus", m.getStatus()); s.put("currentCycle", m.getCurrentCycle());
            s.put("currentInningsNumber", m.getCurrentInningsNumber()); s.put("currentInningsId", m.getCurrentInningsId());
            s.put("lastSeq", m.getLastSeq()); s.put("resultSummary", m.getResultSummary());
        }
        return s;
    }

    public void tickDefaultMatch() {
        if (!enabled || paused.get()) return;
        try {
            if (!leadershipService.tryAcquireOrRenew("sim-" + defaultMatchId)) return;
            BallEventDto event = txTemplate.execute(status -> generateNextBall(defaultMatchId));
            if (event != null) {
                broadcaster.broadcastBall(event);
                aiService.generateCommentaryAsync(defaultMatchId, event.seq());
            }
        } catch (Exception ex) { log.error("Simulator tick error", ex); }
    }

    public Map<String, Object> adminSimulate(String matchId, SimulateRequest req) {
        if (!matchRepository.existsById(matchId))
            throw new ApiException(HttpStatus.NOT_FOUND, "MATCH_NOT_FOUND", "Match not found: " + matchId);
        if (req == null) {
            BallEventDto b = txTemplate.execute(status -> generateNextBall(matchId));
            if (b != null) { broadcaster.broadcastBall(b); aiService.generateCommentaryAsync(matchId, b.seq()); }
            return Map.of("status", "ok", "generatedBalls", b == null ? 0 : 1, "lastSeq", b == null ? 0 : b.seq());
        }
        if (Boolean.TRUE.equals(req.pause()) || "pause".equalsIgnoreCase(req.action())) { paused.set(true); return Map.of("status", "ok", "paused", true); }
        if (Boolean.TRUE.equals(req.resume()) || "resume".equalsIgnoreCase(req.action())) { paused.set(false); return Map.of("status", "ok", "paused", false); }
        if (Boolean.TRUE.equals(req.nextCycle()) || "next_cycle".equalsIgnoreCase(req.action())) {
            txTemplate.executeWithoutResult(status -> startNewCycle(matchId));
            return Map.of("status", "ok", "action", "next_cycle", "match", matchService.getMatch(matchId));
        }
        int count = req.balls() == null ? 1 : Math.max(1, Math.min(18, req.balls()));
        List<Long> seqs = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            BallEventDto b = txTemplate.execute(status -> generateNextBall(matchId));
            if (b != null) { seqs.add(b.seq()); broadcaster.broadcastBall(b); aiService.generateCommentaryAsync(matchId, b.seq()); }
        }
        return Map.of("status", "ok", "generatedBalls", seqs.size(), "seqs", seqs);
    }

    @Transactional
    public void startNewCycle(String matchId) {
        MatchEntity match = matchRepository.findByIdForUpdate(matchId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "MATCH_NOT_FOUND", "Match not found"));
        int nextCycle = match.getCurrentCycle() + 1;
        match.setCurrentCycle(nextCycle); match.setCurrentInningsNumber(1);
        match.setStatus("LIVE"); match.setResultSummary(null); match.setUpdatedAt(Instant.now());
        Innings inn = createInnings(match, 1, nextCycle, match.getTeamA(), match.getTeamB(), null);
        match.setCurrentInningsId(inn.getId());
        matchRepository.save(match);
        states.remove(inn.getId());
    }

    @Transactional
    public BallEventDto generateNextBall(String matchId) {
        MatchEntity match = matchRepository.findByIdForUpdate(matchId).orElse(null);
        if (match == null) return null;
        Innings innings = ensureActiveInnings(match);
        if ("COMPLETED".equals(match.getStatus()) || "COMPLETED".equals(innings.getStatus())) {
            int nextCycle = match.getCurrentCycle() + 1;
            match.setCurrentCycle(nextCycle); match.setCurrentInningsNumber(1);
            match.setStatus("LIVE"); match.setResultSummary(null);
            innings = createInnings(match, 1, nextCycle, match.getTeamA(), match.getTeamB(), null);
            match.setCurrentInningsId(innings.getId());
            matchRepository.save(match);
            states.remove(innings.getId());
        }
        RuntimeState st = getOrRecoverState(match, innings);
        long nextSeq = Math.max(match.getLastSeq(), ballRepository.findMaxSeqByMatchId(matchId)) + 1;
        int overNum = (innings.getLegalBalls() / 6) + 1;
        int ballNum = (innings.getLegalBalls() % 6) + 1;
        Outcome o = rollDelivery();

        Ball ball = new Ball();
        ball.setMatchId(matchId); ball.setSeq(nextSeq); ball.setInnings(innings.getId());
        ball.setInningsNumber(innings.getInningsNumber()); ball.setMatchCycle(match.getCurrentCycle());
        ball.setOverNumber(overNum); ball.setBallNumber(ballNum);
        ball.setStriker(st.striker); ball.setNonStriker(st.nonStriker); ball.setBowler(st.bowler);
        ball.setBatterRuns(o.bat); ball.setExtraRuns(o.ext); ball.setExtraType(o.extType);
        ball.setTotalRuns(o.bat + o.ext); ball.setLegal(o.legal); ball.setWicket(o.wicket);
        ball.setWicketType(o.wktType); ball.setDismissedPlayer(o.wicket ? st.striker : null);
        ball.setCommentarySource("FALLBACK");
        ball.setCommentaryStatus(Boolean.TRUE.equals(aiService.getStatus(matchId).get("configured")) ? "PENDING" : "FAILED");
        ball.setCommentary(aiService.buildFallbackCommentary(ball));
        ball = ballRepository.save(ball);

        innings.setTotalRuns(innings.getTotalRuns() + ball.getTotalRuns());
        innings.setExtrasTotal(innings.getExtrasTotal() + ball.getExtraRuns());
        if ("WIDE".equals(ball.getExtraType())) innings.setWides(innings.getWides() + ball.getExtraRuns());
        if ("NO_BALL".equals(ball.getExtraType())) innings.setNoBalls(innings.getNoBalls() + ball.getExtraRuns());
        if ("BYE".equals(ball.getExtraType())) innings.setByes(innings.getByes() + ball.getExtraRuns());
        if ("LEG_BYE".equals(ball.getExtraType())) innings.setLegByes(innings.getLegByes() + ball.getExtraRuns());
        if (ball.isLegal()) innings.setLegalBalls(innings.getLegalBalls() + 1);
        if (ball.isWicket()) {
            innings.setWickets(innings.getWickets() + 1);
            st.out.add(st.striker);
            if (innings.getWickets() < 10 && st.nextIdx < st.batLineup.size()) st.striker = st.batLineup.get(st.nextIdx++);
        }
        int rotRuns = ball.getBatterRuns() + ("BYE".equals(ball.getExtraType()) || "LEG_BYE".equals(ball.getExtraType()) ? ball.getExtraRuns() : 0);
        if (!ball.isWicket() && rotRuns % 2 == 1) swap(st);
        boolean overDone = ball.isLegal() && (innings.getLegalBalls() % 6 == 0);
        if (overDone) { swap(st); rotateBowler(st); }

        match.setLastSeq(nextSeq); match.setUpdatedAt(Instant.now());
        inningsRepository.save(innings); matchRepository.save(match);
        if (overDone) predictionService.scoreCompletedOver(matchId, innings.getId(), overNum);

        BallEventDto dto = matchService.toBallEvent(ball, innings, match.getOversPerInnings());

        boolean allOut = innings.getWickets() >= 10;
        boolean oversDone = innings.getLegalBalls() >= match.getOversPerInnings() * 6;
        boolean chased = innings.getTarget() != null && innings.getTotalRuns() >= innings.getTarget();
        if (allOut || oversDone || chased) {
            innings.setStatus("COMPLETED"); innings.setCompletedAt(Instant.now());
            inningsRepository.save(innings);
            predictionService.voidPendingForInnings(matchId, innings.getId());
            aiService.generateAndSaveInningsSummary(innings, matchService.buildInningsScorecard(innings, match.getOversPerInnings()));
            if (innings.getInningsNumber() == 1) {
                Innings second = createInnings(match, 2, match.getCurrentCycle(), match.getTeamB(), match.getTeamA(), innings.getTotalRuns() + 1);
                match.setCurrentInningsId(second.getId()); match.setCurrentInningsNumber(2); matchRepository.save(match);
                states.remove(innings.getId()); states.remove(second.getId());
            } else {
                String res = chased ? innings.getBattingTeam().getName() + " won by " + (10 - innings.getWickets()) + " wicket(s)"
                        : (innings.getTotalRuns() == innings.getTarget() - 1 ? "Match tied!"
                        : innings.getBowlingTeam().getName() + " won by " + ((innings.getTarget() - 1) - innings.getTotalRuns()) + " run(s)");
                match.setStatus("COMPLETED"); match.setResultSummary(res); matchRepository.save(match);
                states.remove(innings.getId());
            }
        }
        return dto;
    }

    private Innings ensureActiveInnings(MatchEntity m) {
        if (m.getCurrentInningsId() != null) {
            Optional<Innings> o = inningsRepository.findById(m.getCurrentInningsId());
            if (o.isPresent()) return o.get();
        }
        Optional<Innings> latest = inningsRepository.findTopByMatchIdOrderByIdDesc(m.getId());
        if (latest.isPresent()) {
            m.setCurrentInningsId(latest.get().getId()); m.setCurrentInningsNumber(latest.get().getInningsNumber());
            m.setCurrentCycle(latest.get().getMatchCycle()); matchRepository.save(m); return latest.get();
        }
        Innings first = createInnings(m, 1, m.getCurrentCycle(), m.getTeamA(), m.getTeamB(), null);
        m.setCurrentInningsId(first.getId()); m.setCurrentInningsNumber(1); matchRepository.save(m); return first;
    }

    private Innings createInnings(MatchEntity m, int num, int cycle, Team bat, Team bowl, Integer target) {
        Innings i = new Innings();
        i.setMatchId(m.getId()); i.setInningsNumber(num); i.setMatchCycle(cycle);
        i.setBattingTeam(bat); i.setBowlingTeam(bowl); i.setTarget(target); i.setStatus("IN_PROGRESS");
        return inningsRepository.save(i);
    }

    private RuntimeState getOrRecoverState(MatchEntity m, Innings inn) {
        return states.computeIfAbsent(inn.getId(), id -> {
            List<String> bat = playerRepository.findByTeamIdOrderByBattingOrderAsc(inn.getBattingTeam().getId()).stream().map(Player::getName).toList();
            List<String> bowl = playerRepository.findByTeamIdOrderByBattingOrderAsc(inn.getBowlingTeam().getId()).stream().map(Player::getName).toList();
            RuntimeState st = new RuntimeState(bat, bowl);
            for (Ball b : ballRepository.findByMatchIdAndInningsOrderBySeqAsc(m.getId(), id)) {
                st.striker = b.getStriker(); st.nonStriker = b.getNonStriker(); st.bowler = b.getBowler();
                if (b.isWicket()) {
                    st.out.add(b.getDismissedPlayer() != null ? b.getDismissedPlayer() : b.getStriker());
                    while (st.nextIdx < st.batLineup.size() && (st.out.contains(st.batLineup.get(st.nextIdx)) || st.batLineup.get(st.nextIdx).equals(st.nonStriker))) st.nextIdx++;
                    if (st.nextIdx < st.batLineup.size()) st.striker = st.batLineup.get(st.nextIdx++);
                } else {
                    int r = b.getBatterRuns() + ("BYE".equals(b.getExtraType()) || "LEG_BYE".equals(b.getExtraType()) ? b.getExtraRuns() : 0);
                    if (r % 2 == 1) swap(st);
                }
                if (b.isLegal() && b.getBallNumber() == 6) { swap(st); rotateBowler(st); }
            }
            return st;
        });
    }

    private void swap(RuntimeState s) { String t = s.striker; s.striker = s.nonStriker; s.nonStriker = t; }
    private void rotateBowler(RuntimeState s) {
        int start = Math.max(5, s.bowlLineup.size() - 6), size = s.bowlLineup.size() - start;
        if (size <= 0) return;
        int next = start + ((s.lastBowlerIdx - start + 1 + size) % size);
        if (next == s.lastBowlerIdx && size > 1) next = start + ((next - start + 1) % size);
        s.lastBowlerIdx = next; s.bowler = s.bowlLineup.get(next);
    }

    private record Outcome(int bat, int ext, String extType, boolean legal, boolean wicket, String wktType) {}
    private Outcome rollDelivery() {
        int r = random.nextInt(100);
        if (r < 28) return new Outcome(0, 0, null, true, false, null);
        if (r < 57) return new Outcome(1, 0, null, true, false, null);
        if (r < 68) return new Outcome(2, 0, null, true, false, null);
        if (r < 70) return new Outcome(3, 0, null, true, false, null);
        if (r < 81) return new Outcome(4, 0, null, true, false, null);
        if (r < 88) return new Outcome(6, 0, null, true, false, null);
        if (r < 93) return new Outcome(0, 0, null, true, true, WICKET_TYPES[random.nextInt(WICKET_TYPES.length)]);
        if (r < 96) return new Outcome(0, 1, "WIDE", false, false, null);
        if (r < 98) return new Outcome(random.nextBoolean() ? 0 : 1, 1, "NO_BALL", false, false, null);
        if (r < 99) return new Outcome(0, 1, "LEG_BYE", true, false, null);
        return new Outcome(0, 1, "BYE", true, false, null);
    }
}
