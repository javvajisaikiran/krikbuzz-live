# Krikbuzz Live — Tasks Checklist

- [x] Inspect Windows environment (Java 25, Maven 3.10.3, Node 24, npm 11, Git 2.53, Docker 29, MySQL 8.0.46)
- [x] Initialize Git repository and monorepo structure
- [x] Create `.gitignore`, `.env.example`, `database/init.sql`
- [x] Create `backend/pom.xml` and `application.yml`
- [x] Create Flyway migrations `V1__init_schema.sql` and `V2__seed_teams_players.sql`
- [x] Implement JPA entities and Spring Data repositories
- [x] Implement JWT, BCrypt, `SecurityConfig`, `GlobalExceptionHandler`, `AuthController`
- [x] Implement `CricketUtils`, `MatchService`, `SimulatorLeadershipService`, `CricketSimulatorService`, `SimulatorScheduler`
- [x] Implement native WebSocket (`ClientSession`, `MatchEventBroadcaster`, `MatchWebSocketHandler`, `WebSocketConfig`)
- [x] Implement Redis Pub/Sub bridge (`RedisConfig`, `RedisEventBridge`)
- [x] Implement `PredictionService`, `PredictionController`
- [x] Implement `ChatService`, `ChatController`
- [x] Implement `AiProvider`, `GeminiAiProvider`, `AiGuardrails`, `AiService`, `AiController`, `AdminController`
- [ ] Verify backend compiles and passes `mvn test`
- [ ] Build React + Vite + Tailwind frontend (all 10 pages + responsive mobile nav + dark/light theme + PWA + Voice Ask)
- [ ] Verify frontend builds cleanly (`npm run build`) and passes Vitest tests
- [ ] Create Postman collection & environment
- [ ] Create Dockerfiles, `docker-compose.yml`, `docker-compose.scale.yml`, `nginx/nginx.conf`, GitHub Actions CI
- [ ] Create executable WebSocket 50-client load test, reconnect test, and API contract test scripts
- [ ] Write comprehensive documentation (`README.md`, `docs/*.md`, `TEST_RESULTS.md`, `REQUIREMENTS_TRACEABILITY.md`)
- [ ] Run Git commits and provide final report

## Current Submission Verification (2026-12-27)

- [x] Review the supplied original problem statement and compare the existing project against it.
- [x] Move local host defaults to frontend `5173` and backend/API/WebSocket `5000`; keep MySQL and Redis private in Docker.
- [x] Preserve dedicated `krikbuzz_db` and the existing local H2 file; configure a schema-scoped Compose user and separate Compose networks.
- [x] Add environment-based port/API proxy settings and update README, architecture diagrams, Nginx, Docker and load-test defaults.
- [x] Remove built-in JWT/admin secrets; require configured values and reject JWT secrets shorter than 32 characters.
- [x] Fix stale live-feed snapshot reconciliation, explicit chat/prediction fetch errors, and accessible controls; add focused frontend regression tests.
- [x] Fix duplicate numeric facts causing a 400 in Ask the Match; selected Java tests rerun successfully (8 passed, 0 failed).
- [ ] Run the new `AiServiceTest`; VS Code test discovery did not include this newly added test.
- [ ] Run frontend Vitest tests and production build; terminal execution is blocked because PowerShell and `cmd.exe` are unavailable in this environment.
- [ ] Verify that host ports `5173`, `5000`, and optional `6380` are free before launching any service; no listener check was possible here.
- [ ] Start Docker Compose and verify runtime database isolation without connecting to any other project's databases.
- [ ] Verify WebSocket latency/replay and the simulator live cadence against a running backend.
- [ ] Complete Git status/remotes/history and secret-scan checks in a working Git terminal.
- [ ] Obtain repository visibility and publishing approval before any GitHub push; public repository search returned no result, but a private repository cannot be ruled out.
- [ ] Configure hosting, deploy, and verify the public URL in an unauthenticated/incognito session; no deployment credentials or URL are available.
