package com.krikbuzz.live.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.krikbuzz.live.dto.AiDtos.AskResponse;
import com.krikbuzz.live.dto.AiDtos.InningsSummaryDto;
import com.krikbuzz.live.dto.ChatDtos.ModerationResult;
import com.krikbuzz.live.dto.MatchDtos.*;
import com.krikbuzz.live.entity.Ball;
import com.krikbuzz.live.entity.Innings;
import com.krikbuzz.live.entity.InningsSummary;
import com.krikbuzz.live.repository.BallRepository;
import com.krikbuzz.live.repository.InningsSummaryRepository;
import com.krikbuzz.live.websocket.MatchEventBroadcaster;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
public class AiService {
    private static final Logger log = LoggerFactory.getLogger(AiService.class);
    public static final String UNSUPPORTED_ANSWER = "I cannot answer that question using the available match data.";

    private final AiProvider aiProvider;
    private final ObjectMapper objectMapper;
    private final BallRepository ballRepository;
    private final InningsSummaryRepository summaryRepository;
    private final MatchEventBroadcaster broadcaster;
    private final boolean commentaryEnabled;

    public AiService(AiProvider aiProvider, ObjectMapper objectMapper, BallRepository ballRepository,
                     InningsSummaryRepository summaryRepository, MatchEventBroadcaster broadcaster,
                     @Value("${krikbuzz.ai.commentary-enabled:true}") boolean commentaryEnabled) {
        this.aiProvider = aiProvider; this.objectMapper = objectMapper; this.ballRepository = ballRepository;
        this.summaryRepository = summaryRepository; this.broadcaster = broadcaster; this.commentaryEnabled = commentaryEnabled;
    }

    public Map<String, Object> getStatus(String matchId) {
        Map<String, Object> s = new LinkedHashMap<>();
        s.put("configured", aiProvider.isConfigured());
        s.put("provider", aiProvider.providerName());
        s.put("commentaryEnabled", commentaryEnabled);
        s.put("pendingCommentary", ballRepository.countByMatchIdAndCommentaryStatus(matchId, "PENDING"));
        s.put("generatedCommentary", ballRepository.countByMatchIdAndCommentaryStatus(matchId, "GENERATED"));
        s.put("failedCommentary", ballRepository.countByMatchIdAndCommentaryStatus(matchId, "FAILED"));
        return s;
    }

    public String buildFallbackCommentary(Ball b) {
        String ov = b.getOverNumber() + "." + b.getBallNumber();
        if (b.isWicket()) return String.format("%s — WICKET! %s (%s) dismissed off %s.", ov, b.getDismissedPlayer(), b.getWicketType() != null ? b.getWicketType() : "out", b.getBowler());
        if ("WIDE".equals(b.getExtraType())) return String.format("%s — Wide ball from %s, %d extra run(s) added.", ov, b.getBowler(), b.getTotalRuns());
        if ("NO_BALL".equals(b.getExtraType())) return String.format("%s — No-ball from %s, %d total run(s) off the delivery.", ov, b.getBowler(), b.getTotalRuns());
        if ("BYE".equals(b.getExtraType()) || "LEG_BYE".equals(b.getExtraType())) return String.format("%s — %s to %s, %d %s taken.", ov, b.getBowler(), b.getStriker(), b.getExtraRuns(), b.getExtraType().replace("_", "-").toLowerCase(Locale.ROOT));
        return switch (b.getBatterRuns()) {
            case 0 -> String.format("%s — %s to %s, dot ball.", ov, b.getBowler(), b.getStriker());
            case 4 -> String.format("%s — %s to %s, FOUR runs!", ov, b.getBowler(), b.getStriker());
            case 6 -> String.format("%s — %s to %s, SIX runs!", ov, b.getBowler(), b.getStriker());
            default -> String.format("%s — %s to %s, %d run(s).", ov, b.getBowler(), b.getStriker(), b.getBatterRuns());
        };
    }

    @Async
    public void generateCommentaryAsync(String matchId, long seq) {
        if (!commentaryEnabled || !aiProvider.isConfigured()) return;
        try {
            Optional<Ball> opt = ballRepository.findByMatchIdAndSeq(matchId, seq);
            if (opt.isEmpty()) return;
            Ball ball = opt.get();
            if ("GENERATED".equals(ball.getCommentaryStatus())) return;
            ball.setCommentaryAttempts(ball.getCommentaryAttempts() + 1);
            String payload = objectMapper.writeValueAsString(Map.of(
                    "batter", ball.getStriker(), "bowler", ball.getBowler(), "runs", ball.getTotalRuns(),
                    "batterRuns", ball.getBatterRuns(), "over", ball.getOverNumber() + "." + ball.getBallNumber(),
                    "wicket", ball.isWicket(), "extraType", ball.getExtraType() == null ? "none" : ball.getExtraType()));
            Optional<String> aiLine = aiProvider.generateText(
                    "Write exactly ONE concise cricket commentary sentence (max 22 words) using ONLY the JSON facts. Do NOT invent shot direction, crowd reactions, or extra statistics.",
                    payload, 0.4);
            if (aiLine.isPresent()) {
                String cleaned = AiGuardrails.sanitizePlainText(aiLine.get());
                if (cleaned.length() > 240) cleaned = cleaned.substring(0, 240).trim();
                ball.setCommentary(cleaned);
                ball.setCommentarySource("AI");
                ball.setCommentaryStatus("GENERATED");
                ballRepository.save(ball);
                broadcaster.broadcastEvent(matchId, "commentary_update", seq, Map.of(
                        "type", "commentary_update", "matchId", matchId, "seq", seq,
                        "commentary", cleaned, "commentarySource", "AI", "commentaryStatus", "GENERATED"));
            } else {
                ball.setCommentaryStatus("FAILED");
                ballRepository.save(ball);
            }
        } catch (Exception ex) { log.warn("Async commentary failed for seq={}: {}", seq, ex.getMessage()); }
    }

    public ModerationResult moderateChatMessage(String text) {
        ModerationResult det = AiGuardrails.deterministicModeration(text);
        if (!det.allowed()) return det;
        if (!aiProvider.isConfigured()) return new ModerationResult(true, null);
        String sys = "You are a strict sports chat moderator. Reply ONLY with valid JSON: {\"allowed\": true|false, \"reason\": \"short reason\"}. Block abuse, harassment, threats, hate speech, or spam.";
        Optional<String> raw = aiProvider.generateText(sys, "Message: " + text, 0.0);
        if (raw.isEmpty()) return new ModerationResult(true, null);
        try {
            String s = raw.get();
            int a = s.indexOf('{'), b = s.lastIndexOf('}');
            JsonNode n = objectMapper.readTree(a >= 0 && b > a ? s.substring(a, b + 1) : s);
            if (!n.has("allowed") || !n.get("allowed").isBoolean()) return new ModerationResult(true, null);
            boolean ok = n.get("allowed").asBoolean();
            return new ModerationResult(ok, ok ? null : n.path("reason").asText("Message violated community guidelines"));
        } catch (Exception e) { return new ModerationResult(true, null); }
    }

    public AskResponse askMatch(String question, ScorecardResponse sc, List<Ball> balls) {
        long seq = sc.lastSeq(), innId = sc.currentInningsId();
        String trimmed = question == null ? "" : question.trim();
        if (trimmed.isEmpty() || AiGuardrails.containsPromptInjection(trimmed))
            return new AskResponse(UNSUPPORTED_ANSWER, "deterministic", true, seq, innId);
        ScoreSummaryDto score = sc.currentScore();
        if (score == null)
            return new AskResponse("The match has not started yet. No deliveries have been recorded.", "deterministic", true, seq, innId);
        String q = trimmed.toLowerCase(Locale.ROOT);
        InningsScorecardDto cur = sc.innings().stream().filter(i -> i.inningsId() == score.inningsId()).findFirst()
                .orElse(sc.innings().isEmpty() ? null : sc.innings().get(0));

        if (q.contains("top scorer") || q.contains("most runs") || q.contains("leading scorer") || q.contains("highest score")) {
            if (cur == null || cur.batting().isEmpty()) return new AskResponse(UNSUPPORTED_ANSWER, "deterministic", true, seq, innId);
            BattingRowDto t = cur.batting().stream().max(Comparator.comparingInt(BattingRowDto::runs).thenComparing(b -> -b.balls())).orElseThrow();
            String ans = String.format("%s is the top scorer in the current innings with %d runs off %d balls (SR %.2f).", t.player(), t.runs(), t.balls(), t.strikeRate());
            return polishOrReturn(trimmed, ans, Set.copyOf(List.of(
                    String.valueOf(t.runs()), String.valueOf(t.balls()), String.format(Locale.US, "%.2f", t.strikeRate()))), seq, innId);
        }
        if (q.contains("most wickets") || q.contains("best bowler") || q.contains("top bowler")) {
            if (cur == null || cur.bowling().isEmpty()) return new AskResponse(UNSUPPORTED_ANSWER, "deterministic", true, seq, innId);
            BowlingRowDto t = cur.bowling().stream().max(Comparator.comparingInt(BowlingRowDto::wickets).thenComparing(b -> -b.runs())).orElseThrow();
            String ans = String.format("%s leads the bowling with %d wicket(s) for %d runs in %s overs (econ %.2f).", t.player(), t.wickets(), t.runs(), t.overs(), t.economy());
            return polishOrReturn(trimmed, ans, Set.copyOf(List.of(
                    String.valueOf(t.wickets()), String.valueOf(t.runs()), t.overs(), String.format(Locale.US, "%.2f", t.economy()))), seq, innId);
        }
        if (q.contains("six") || q.contains("6s")) {
            long c = balls.stream().filter(b -> b.getBatterRuns() == 6).count();
            return new AskResponse(String.format("%d six(es) have been hit in the current innings (%s: %d/%d in %s overs).", c, score.battingTeam(), score.runs(), score.wickets(), score.overs()), "deterministic", true, seq, innId);
        }
        if (q.contains("four") || q.contains("4s")) {
            long c = balls.stream().filter(b -> b.getBatterRuns() == 4).count();
            return new AskResponse(String.format("%d four(s) have been hit in the current innings (%s: %d/%d in %s overs).", c, score.battingTeam(), score.runs(), score.wickets(), score.overs()), "deterministic", true, seq, innId);
        }
        if (q.contains("required run rate") || q.contains("rrr") || q.contains("target")) {
            if (score.target() == null) return new AskResponse("This is the first innings, so there is no target or required run rate yet.", "deterministic", true, seq, innId);
            int needed = Math.max(0, score.target() - score.runs());
            String rrr = score.requiredRunRate() == null ? "N/A" : String.format(Locale.US, "%.2f", score.requiredRunRate());
            return new AskResponse(String.format("The target is %d. %s need %d runs from %d balls remaining (RRR: %s).", score.target(), score.battingTeam(), needed, score.ballsRemaining(), rrr), "deterministic", true, seq, innId);
        }
        if (q.contains("run rate") || q.contains("crr")) {
            return new AskResponse(String.format("The current run rate is %.2f (%s are %d/%d in %s overs).", score.currentRunRate(), score.battingTeam(), score.runs(), score.wickets(), score.overs()), "deterministic", true, seq, innId);
        }
        if (q.contains("balls remaining") || q.contains("how many balls") || q.contains("overs left")) {
            return new AskResponse(String.format("There are %d legal balls remaining in the current innings (%s overs bowled).", score.ballsRemaining(), score.overs()), "deterministic", true, seq, innId);
        }
        if (q.contains("strike rate")) {
            if (cur == null) return new AskResponse(UNSUPPORTED_ANSWER, "deterministic", true, seq, innId);
            BattingRowDto t = cur.batting().stream().filter(b -> b.balls() > 0).max(Comparator.comparingDouble(BattingRowDto::strikeRate)).orElse(null);
            if (t == null) return new AskResponse(UNSUPPORTED_ANSWER, "deterministic", true, seq, innId);
            return new AskResponse(String.format("%s has the highest strike rate at %.2f (%d runs off %d balls).", t.player(), t.strikeRate(), t.runs(), t.balls()), "deterministic", true, seq, innId);
        }
        if (q.contains("last over") || q.contains("previous over")) {
            int ov = Math.max(1, score.legalBalls() / 6);
            List<Ball> ob = balls.stream().filter(b -> b.getOverNumber() == ov).toList();
            if (ob.isEmpty()) return new AskResponse("No deliveries have been completed in an over yet.", "deterministic", true, seq, innId);
            int r = ob.stream().mapToInt(Ball::getTotalRuns).sum();
            long w = ob.stream().filter(Ball::isWicket).count();
            return new AskResponse(String.format("Over %d produced %d run(s) and %d wicket(s) across %d deliveries (bowled by %s).", ov, r, w, ob.size(), ob.get(0).getBowler()), "deterministic", true, seq, innId);
        }
        if (q.contains("score") || q.contains("match") || q.contains("winning") || q.contains("batting") || q.contains("status") || q.contains("summary")) {
            String ans = String.format("%s are %d/%d in %s overs against %s (CRR %.2f). Status: %s.", score.battingTeam(), score.runs(), score.wickets(), score.overs(), score.bowlingTeam(), score.currentRunRate(), sc.status());
            if (score.target() != null) ans += String.format(" Target: %d (%d balls remaining).", score.target(), score.ballsRemaining());
            return new AskResponse(ans, "deterministic", true, seq, innId);
        }
        return new AskResponse(UNSUPPORTED_ANSWER, "deterministic", true, seq, innId);
    }

    private AskResponse polishOrReturn(String q, String verified, Set<String> allowed, long seq, long innId) {
        if (!aiProvider.isConfigured()) return new AskResponse(verified, "deterministic", true, seq, innId);
        Optional<String> pol = aiProvider.generateText("Rewrite this verified cricket fact into one clear sentence. Do NOT add or change any numbers.", "Question: " + q + "\nFact: " + verified, 0.2);
        if (pol.isPresent() && AiGuardrails.validateNumericClaims(pol.get(), allowed))
            return new AskResponse(AiGuardrails.sanitizePlainText(pol.get()), "gemini", true, seq, innId);
        return new AskResponse(verified, "deterministic", true, seq, innId);
    }

    @Transactional
    public InningsSummaryDto generateAndSaveInningsSummary(Innings innings, InningsScorecardDto sc) {
        Optional<InningsSummary> ex = summaryRepository.findByMatchIdAndInnings(innings.getMatchId(), innings.getId());
        if (ex.isPresent()) return toDto(ex.get());
        String topBat = sc.batting().stream().max(Comparator.comparingInt(BattingRowDto::runs)).map(b -> String.format("%s: %d (%d)", b.player(), b.runs(), b.balls())).orElse("N/A");
        String topBowl = sc.bowling().stream().max(Comparator.comparingInt(BowlingRowDto::wickets).thenComparing(b -> -b.runs())).map(b -> String.format("%s: %d/%d (%s)", b.player(), b.wickets(), b.runs(), b.overs())).orElse("N/A");
        List<String> highlights = List.of(
                String.format("%s posted %d/%d in %s overs (RR %.2f).", sc.battingTeam(), sc.totalRuns(), sc.wickets(), sc.overs(), sc.currentRunRate()),
                String.format("Top batting display: %s.", topBat),
                String.format("Standout bowling: %s.", topBowl));
        String summary = String.format("%s finished on %d/%d in %s overs against %s. Extras: %d.", sc.battingTeam(), sc.totalRuns(), sc.wickets(), sc.overs(), sc.bowlingTeam(), sc.extras().total());
        if (aiProvider.isConfigured()) {
            Optional<String> ai = aiProvider.generateText("Summarize in 2 concise sentences using ONLY these facts.", summary + " Top batter: " + topBat + ". Top bowler: " + topBowl, 0.3);
            if (ai.isPresent()) summary = AiGuardrails.sanitizePlainText(ai.get());
        }
        String hj = "[]";
        try { hj = objectMapper.writeValueAsString(highlights); } catch (Exception ignored) {}
        InningsSummary e = new InningsSummary();
        e.setMatchId(innings.getMatchId()); e.setInnings(innings.getId()); e.setInningsNumber(innings.getInningsNumber());
        e.setSummaryText(summary); e.setHighlightsJson(hj); e.setTopBatter(topBat); e.setTopBowler(topBowl);
        e = summaryRepository.save(e);
        InningsSummaryDto dto = toDto(e);
        broadcaster.broadcastEvent(innings.getMatchId(), "innings_summary", 0L, Map.of("type", "innings_summary", "summary", dto));
        return dto;
    }

    public InningsSummaryDto toDto(InningsSummary s) {
        List<String> hl;
        try { hl = objectMapper.readValue(s.getHighlightsJson(), objectMapper.getTypeFactory().constructCollectionType(List.class, String.class)); }
        catch (Exception e) { hl = List.of(); }
        return new InningsSummaryDto(s.getMatchId(), s.getInnings(), s.getInningsNumber(), s.getSummaryText(), hl, s.getTopBatter(), s.getTopBowler(), s.getCreatedAt());
    }
}
