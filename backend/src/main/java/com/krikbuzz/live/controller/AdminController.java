package com.krikbuzz.live.controller;

import com.krikbuzz.live.ai.AiService;
import com.krikbuzz.live.simulator.CricketSimulatorService;
import com.krikbuzz.live.websocket.MatchEventBroadcaster;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminController {
    private final CricketSimulatorService simulatorService;
    private final AiService aiService;
    private final MatchEventBroadcaster broadcaster;
    public AdminController(CricketSimulatorService s, AiService a, MatchEventBroadcaster b) {
        simulatorService = s; aiService = a; broadcaster = b;
    }
    @GetMapping("/status")
    public Map<String, Object> status(@RequestParam(name = "matchId", defaultValue = "demo") String matchId) {
        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("timestamp", Instant.now().toString());
        resp.put("simulator", simulatorService.getStatus(matchId));
        resp.put("ai", aiService.getStatus(matchId));
        resp.put("totalConnectedClients", broadcaster.getTotalConnectedClientCount());
        return resp;
    }
}
