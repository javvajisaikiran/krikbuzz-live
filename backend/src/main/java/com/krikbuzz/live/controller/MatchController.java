package com.krikbuzz.live.controller;

import com.krikbuzz.live.dto.AiDtos.InningsSummaryDto;
import com.krikbuzz.live.dto.MatchDtos.*;
import com.krikbuzz.live.service.MatchService;
import com.krikbuzz.live.simulator.CricketSimulatorService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/matches")
public class MatchController {
    private final MatchService matchService;
    private final CricketSimulatorService simulatorService;
    public MatchController(MatchService matchService, CricketSimulatorService simulatorService) {
        this.matchService = matchService; this.simulatorService = simulatorService;
    }
    @GetMapping public List<MatchSummaryDto> listMatches() { return matchService.listMatches(); }
    @GetMapping("/{id}") public MatchSummaryDto getMatch(@PathVariable("id") String id) { return matchService.getMatch(id); }
    @GetMapping("/{id}/balls") public BallsResponse getBalls(@PathVariable("id") String id, @RequestParam(name = "since", defaultValue = "0") long since) {
        return new BallsResponse(matchService.getBallsSince(id, since));
    }
    @GetMapping("/{id}/scorecard") public ScorecardResponse getScorecard(@PathVariable("id") String id) { return matchService.getScorecard(id); }
    @GetMapping("/{id}/summaries") public List<InningsSummaryDto> getSummaries(@PathVariable("id") String id) { return matchService.getSummaries(id); }
    @PostMapping("/{id}/simulate") @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Map<String, Object>> simulate(@PathVariable("id") String id, @RequestBody(required = false) SimulateRequest req) {
        return ResponseEntity.ok(simulatorService.adminSimulate(id, req));
    }
}
