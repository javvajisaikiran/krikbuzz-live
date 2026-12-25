package com.krikbuzz.live.controller;

import com.krikbuzz.live.dto.PredictionDtos.*;
import com.krikbuzz.live.security.CustomUserPrincipal;
import com.krikbuzz.live.service.PredictionService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/matches/{id}")
public class PredictionController {
    private final PredictionService predictionService;
    public PredictionController(PredictionService predictionService) { this.predictionService = predictionService; }

    @PostMapping("/predictions")
    public ResponseEntity<PredictionDto> submit(@PathVariable("id") String matchId, @AuthenticationPrincipal CustomUserPrincipal p, @Valid @RequestBody PredictionRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(predictionService.submitPrediction(matchId, p.getId(), req));
    }
    @GetMapping("/predictions/status")
    public PredictionStatusDto status(@PathVariable("id") String matchId, @AuthenticationPrincipal CustomUserPrincipal p) {
        return predictionService.getPredictionStatus(matchId, p == null ? null : p.getId());
    }
    @GetMapping("/leaderboard")
    public LeaderboardResponse leaderboard(@PathVariable("id") String matchId, @AuthenticationPrincipal CustomUserPrincipal p) {
        return predictionService.getLeaderboard(matchId, p == null ? null : p.getId());
    }
}
