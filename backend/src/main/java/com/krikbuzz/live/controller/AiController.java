package com.krikbuzz.live.controller;

import com.krikbuzz.live.ai.AiService;
import com.krikbuzz.live.dto.AiDtos.AskRequest;
import com.krikbuzz.live.dto.AiDtos.AskResponse;
import com.krikbuzz.live.service.MatchService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/matches/{id}")
public class AiController {
    private final AiService aiService;
    private final MatchService matchService;
    public AiController(AiService aiService, MatchService matchService) { this.aiService = aiService; this.matchService = matchService; }
    @PostMapping("/ask")
    public AskResponse ask(@PathVariable("id") String matchId, @Valid @RequestBody AskRequest req) {
        return aiService.askMatch(req.question(), matchService.getScorecard(matchId), matchService.getCurrentInningsBalls(matchId));
    }
}
