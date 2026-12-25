# Requirements Traceability Matrix

| ID | Area | Implementation | Tests | Status |
|---|---|---|---|---|
| M1 | Auth & RBAC (10 pts) | `AuthController`, `AuthService`, `JwtService`, `SecurityConfig`, `AdminBootstrap` | `KrikbuzzIntegrationTest` | Tested and passed (H2) |
| M2 | Live feed & Cricket Engine (12 pts) | `CricketSimulatorService`, `CricketUtils`, `MatchService`, Flyway `V1`/`V2` | `CricketUtilsTest`, `KrikbuzzIntegrationTest` | Tested and passed (H2); MySQL runtime blocked on password |
| M3 | Native WebSocket & Replay (20 pts) | `ClientSession`, `MatchEventBroadcaster`, `MatchWebSocketHandler`, `useMatchSocket.js` | `tests/load/ws-load-test.mjs` | Implemented; live 50-client run pending backend startup |
| M4 | Predictions & Leaderboard (15 pts) | `PredictionService`, `PredictionController`, `PredictionsPage`, `LeaderboardPage` | `CricketUtilsTest`, `KrikbuzzIntegrationTest` | Tested and passed (H2) |
| M5 | Fan Chat & Moderation (10 pts) | `ChatService`, `ChatController`, `AiGuardrails`, `ChatPage` | `AiGuardrailsTest`, `KrikbuzzIntegrationTest` | Tested and passed (H2) |
| M6 | AI Features (18 pts) | `GeminiAiProvider`, `AiService`, `AiController`, `AskMatchPage` | `AiGuardrailsTest`, `KrikbuzzIntegrationTest` | Implemented; real Gemini verification blocked on `GEMINI_API_KEY` |
| M7 | Frontend UI/UX (15 pts) | All 10 React pages, `MainLayout`, dark/light theme, mobile nav | Vitest + `vite build` | In progress |
| G1 | Redis Scaling (2 instances) | `RedisConfig`, `RedisEventBridge`, `SimulatorLeadershipService`, `docker-compose.scale.yml` | Pending Docker daemon | Implemented |
| G2 | AI Innings Summary | `AiService.generateAndSaveInningsSummary`, `InningsSummary` entity | Pending full innings run | Implemented |
| B1–B3 | Bonus (PWA, Wicket Alerts, Voice Ask) | `manifest.json`, `sw.js`, `ScoreboardHero.jsx`, `AskMatchPage.jsx` | Build verified | Implemented |
