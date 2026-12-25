package com.krikbuzz.live.service;

import com.krikbuzz.live.ai.AiService;
import com.krikbuzz.live.dto.AiDtos.InningsSummaryDto;
import com.krikbuzz.live.dto.MatchDtos.*;
import com.krikbuzz.live.entity.*;
import com.krikbuzz.live.exception.ApiException;
import com.krikbuzz.live.repository.*;
import com.krikbuzz.live.simulator.CricketUtils;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
public class MatchService {
    private final MatchRepository matchRepository;
    private final InningsRepository inningsRepository;
    private final BallRepository ballRepository;
    private final InningsSummaryRepository summaryRepository;
    private final AiService aiService;

    public MatchService(MatchRepository matchRepository, InningsRepository inningsRepository,
                        BallRepository ballRepository, InningsSummaryRepository summaryRepository, AiService aiService) {
        this.matchRepository = matchRepository; this.inningsRepository = inningsRepository;
        this.ballRepository = ballRepository; this.summaryRepository = summaryRepository; this.aiService = aiService;
    }

    @Transactional(readOnly = true)
    public List<MatchSummaryDto> listMatches() { return matchRepository.findAll().stream().map(this::toMatchSummary).toList(); }

    @Transactional(readOnly = true)
    public MatchSummaryDto getMatch(String matchId) {
        return toMatchSummary(matchRepository.findById(matchId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "MATCH_NOT_FOUND", "Match not found: " + matchId)));
    }

    @Transactional(readOnly = true)
    public List<BallEventDto> getBallsSince(String matchId, long sinceSeq) {
        MatchEntity match = matchRepository.findById(matchId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "MATCH_NOT_FOUND", "Match not found: " + matchId));
        Map<Long, Innings> imap = new HashMap<>();
        for (Innings inn : inningsRepository.findByMatchIdOrderByIdDesc(matchId)) imap.put(inn.getId(), inn);
        return ballRepository.findByMatchIdAndSeqGreaterThanOrderBySeqAsc(matchId, Math.max(0L, sinceSeq)).stream()
                .map(b -> toBallEvent(b, imap.get(b.getInnings()), match.getOversPerInnings())).toList();
    }

    @Transactional(readOnly = true)
    public ScorecardResponse getScorecard(String matchId) {
        MatchEntity match = matchRepository.findById(matchId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "MATCH_NOT_FOUND", "Match not found: " + matchId));
        List<InningsScorecardDto> scs = inningsRepository.findByMatchIdAndMatchCycleOrderByInningsNumberAsc(matchId, match.getCurrentCycle())
                .stream().map(i -> buildInningsScorecard(i, match.getOversPerInnings())).toList();
        ScoreSummaryDto cur = match.getCurrentInningsId() == null ? null : inningsRepository.findById(match.getCurrentInningsId())
                .map(i -> toScoreSummary(i, match.getOversPerInnings())).orElse(null);
        List<InningsSummaryDto> summaries = summaryRepository.findByMatchIdOrderByInningsDesc(matchId).stream().map(aiService::toDto).limit(6).toList();
        return new ScorecardResponse(match.getId(), match.getTitle(), match.getStatus(), match.isSimulated(), match.getResultSummary(),
                match.getLastSeq(), match.getCurrentCycle(), match.getCurrentInningsId() == null ? 0L : match.getCurrentInningsId(), cur, scs, summaries);
    }

    @Transactional(readOnly = true)
    public List<Ball> getCurrentInningsBalls(String matchId) {
        MatchEntity match = matchRepository.findById(matchId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "MATCH_NOT_FOUND", "Match not found: " + matchId));
        return match.getCurrentInningsId() == null ? List.of() : ballRepository.findByMatchIdAndInningsOrderBySeqAsc(matchId, match.getCurrentInningsId());
    }

    @Transactional(readOnly = true)
    public List<InningsSummaryDto> getSummaries(String matchId) {
        return summaryRepository.findByMatchIdOrderByInningsDesc(matchId).stream().map(aiService::toDto).toList();
    }

    public InningsScorecardDto buildInningsScorecard(Innings inn, int oversPerInnings) {
        List<Ball> balls = ballRepository.findByMatchIdAndInningsOrderBySeqAsc(inn.getMatchId(), inn.getId());
        class Bat { final String name; int runs, balls, fours, sixes; String dismissal = "not out"; boolean out; Bat(String n) { name = n; } }
        class Bowl { final String name; int legalBalls, runs, wickets, wides, noBalls; Map<Integer, Integer> rpo = new HashMap<>(), lpo = new HashMap<>(); Bowl(String n) { name = n; } }
        Map<String, Bat> batters = new LinkedHashMap<>();
        Map<String, Bowl> bowlers = new LinkedHashMap<>();
        List<FallOfWicketDto> fow = new ArrayList<>();
        List<PartnershipDto> partnerships = new ArrayList<>();
        List<String> recent = new ArrayList<>();
        int teamRuns = 0, wktCount = 0, pRuns = 0, pBalls = 0;
        String p1 = null, p2 = null;

        for (Ball b : balls) {
            teamRuns += b.getTotalRuns();
            Bat st = batters.computeIfAbsent(b.getStriker(), Bat::new);
            batters.computeIfAbsent(b.getNonStriker(), Bat::new);
            Bowl bw = bowlers.computeIfAbsent(b.getBowler(), Bowl::new);
            if (p1 == null) { p1 = b.getStriker(); p2 = b.getNonStriker(); }
            pRuns += b.getTotalRuns();
            if (b.isLegal()) pBalls++;
            if (!"WIDE".equals(b.getExtraType())) st.balls++;
            st.runs += b.getBatterRuns();
            if (b.getBatterRuns() == 4) st.fours++;
            if (b.getBatterRuns() == 6) st.sixes++;
            if (b.isLegal()) { bw.legalBalls++; bw.lpo.merge(b.getOverNumber(), 1, Integer::sum); }
            if ("WIDE".equals(b.getExtraType())) { bw.wides++; bw.runs += b.getTotalRuns(); }
            else if ("NO_BALL".equals(b.getExtraType())) { bw.noBalls++; bw.runs += b.getTotalRuns(); }
            else if (!"BYE".equals(b.getExtraType()) && !"LEG_BYE".equals(b.getExtraType())) bw.runs += b.getTotalRuns();
            bw.rpo.merge(b.getOverNumber(), ("BYE".equals(b.getExtraType()) || "LEG_BYE".equals(b.getExtraType())) ? 0 : b.getTotalRuns(), Integer::sum);
            if (b.isWicket()) {
                wktCount++;
                String dis = b.getDismissedPlayer() != null ? b.getDismissedPlayer() : b.getStriker();
                Bat out = batters.computeIfAbsent(dis, Bat::new);
                out.out = true;
                String kind = b.getWicketType() != null ? b.getWicketType() : "out";
                out.dismissal = kind + " b " + b.getBowler();
                if (!"run out".equalsIgnoreCase(kind)) bw.wickets++;
                fow.add(new FallOfWicketDto(wktCount, dis, teamRuns, b.getOverNumber() + "." + b.getBallNumber()));
                partnerships.add(new PartnershipDto(p1, p2, pRuns, pBalls, false));
                p1 = null; p2 = null; pRuns = 0; pBalls = 0;
            }
            if (b.isWicket()) recent.add("W");
            else if ("WIDE".equals(b.getExtraType())) recent.add(b.getTotalRuns() + "wd");
            else if ("NO_BALL".equals(b.getExtraType())) recent.add(b.getTotalRuns() + "nb");
            else if ("BYE".equals(b.getExtraType())) recent.add(b.getExtraRuns() + "b");
            else if ("LEG_BYE".equals(b.getExtraType())) recent.add(b.getExtraRuns() + "lb");
            else recent.add(String.valueOf(b.getBatterRuns()));
        }
        if (p1 != null) partnerships.add(new PartnershipDto(p1, p2, pRuns, pBalls, "IN_PROGRESS".equals(inn.getStatus())));

        List<BattingRowDto> batRows = batters.values().stream().map(b ->
                new BattingRowDto(b.name, b.runs, b.balls, b.fours, b.sixes, CricketUtils.strikeRate(b.runs, b.balls), b.dismissal, !b.out && "IN_PROGRESS".equals(inn.getStatus()))).toList();
        List<BowlingRowDto> bowlRows = bowlers.values().stream().map(bw -> {
            int maidens = 0;
            for (var e : bw.lpo.entrySet()) if (e.getValue() >= 6 && bw.rpo.getOrDefault(e.getKey(), 0) == 0) maidens++;
            return new BowlingRowDto(bw.name, bw.legalBalls, CricketUtils.formatOvers(bw.legalBalls), maidens, bw.runs, bw.wickets, CricketUtils.economy(bw.runs, bw.legalBalls), bw.wides, bw.noBalls);
        }).toList();
        List<String> last12 = recent.size() > 12 ? recent.subList(recent.size() - 12, recent.size()) : recent;
        return new InningsScorecardDto(inn.getId(), inn.getInningsNumber(), inn.getMatchCycle(),
                inn.getBattingTeam().getName(), inn.getBattingTeam().getShortName(),
                inn.getBowlingTeam().getName(), inn.getBowlingTeam().getShortName(),
                inn.getTotalRuns(), inn.getWickets(), inn.getLegalBalls(), CricketUtils.formatOvers(inn.getLegalBalls()),
                CricketUtils.currentRunRate(inn.getTotalRuns(), inn.getLegalBalls()),
                CricketUtils.requiredRunRate(inn.getTarget(), inn.getTotalRuns(), inn.getLegalBalls(), oversPerInnings),
                inn.getTarget(), inn.getStatus(),
                new ExtrasDto(inn.getExtrasTotal(), inn.getWides(), inn.getNoBalls(), inn.getByes(), inn.getLegByes()),
                batRows, bowlRows, fow, partnerships, last12);
    }

    public BallEventDto toBallEvent(Ball b, Innings inn, int oversPerInnings) {
        return new BallEventDto("ball", b.getSeq(), b.getMatchId(), b.getInnings(), b.getInningsNumber(), b.getMatchCycle(),
                b.getOverNumber(), b.getBallNumber(), b.getOverNumber() + "." + b.getBallNumber(),
                b.getTotalRuns(), b.getBatterRuns(), b.getExtraRuns(), b.getExtraType(),
                b.isWicket(), b.getWicketType(), b.getDismissedPlayer(), b.isLegal(),
                b.getStriker(), b.getNonStriker(), b.getBowler(),
                b.getCommentary(), b.getCommentarySource(), b.getCommentaryStatus(),
                inn == null ? null : toScoreSummary(inn, oversPerInnings),
                System.currentTimeMillis(), b.getCreatedAt().toString());
    }

    public ScoreSummaryDto toScoreSummary(Innings inn, int oversPerInnings) {
        int rem = Math.max(0, (oversPerInnings * 6) - inn.getLegalBalls());
        return new ScoreSummaryDto(inn.getId(), inn.getInningsNumber(), inn.getMatchCycle(),
                inn.getBattingTeam().getName(), inn.getBattingTeam().getShortName(),
                inn.getBowlingTeam().getName(), inn.getBowlingTeam().getShortName(),
                inn.getTotalRuns(), inn.getWickets(), inn.getLegalBalls(), CricketUtils.formatOvers(inn.getLegalBalls()),
                CricketUtils.currentRunRate(inn.getTotalRuns(), inn.getLegalBalls()),
                CricketUtils.requiredRunRate(inn.getTarget(), inn.getTotalRuns(), inn.getLegalBalls(), oversPerInnings),
                inn.getTarget(), rem, inn.getExtrasTotal(), inn.getStatus());
    }

    private MatchSummaryDto toMatchSummary(MatchEntity m) {
        ScoreSummaryDto cur = m.getCurrentInningsId() == null ? null : inningsRepository.findById(m.getCurrentInningsId())
                .map(i -> toScoreSummary(i, m.getOversPerInnings())).orElse(null);
        return new MatchSummaryDto(m.getId(), m.getTitle(), toTeamDto(m.getTeamA()), toTeamDto(m.getTeamB()),
                m.getStatus(), m.getCurrentCycle(), m.getCurrentInningsNumber(),
                m.getCurrentInningsId() == null ? 0L : m.getCurrentInningsId(),
                m.getLastSeq(), m.getOversPerInnings(), m.isSimulated(), m.getResultSummary(), cur, m.getUpdatedAt());
    }

    private TeamDto toTeamDto(Team t) { return new TeamDto(t.getId(), t.getName(), t.getShortName(), t.getLogoRef(), t.getPrimaryColor()); }
}
