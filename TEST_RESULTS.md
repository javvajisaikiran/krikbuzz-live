# Test Results — Krikbuzz Live

## Current Change Verification (2026-12-27)
- **Port configuration audit**: Updated local and Docker defaults to frontend `5173` and backend/API/WebSocket `5000`; runtime config contains no binding to reserved ports. Host port occupancy was **not checked** because this environment has no PowerShell or `cmd.exe`; do not treat the defaults as confirmed free.
- **Database isolation audit**: Runtime configuration targets only the dedicated `krikbuzz_db` schema; Compose uses the `krikbuzz_app` account and private database/network volumes, and local fallback retains its dedicated H2 file. Runtime isolation was **not integration-tested**.
- **Backend tests**: VS Code Java test runner discovered and ran all five backend test classes: **9 passed, 0 failed**, including the integration workflow, JWT secret validation, and the duplicate-numeric-facts Ask regression. The Maven CLI suite was not run because PowerShell and `cmd.exe` are unavailable.
- **Frontend regression tests / production build**: **Not run**. VS Code test discovery has no controller for the Vitest file, and the configured commands cannot run because PowerShell and `cmd.exe` are unavailable. Re-run `npm --prefix frontend test` and `npm --prefix frontend run build` in a working terminal.
- **Deployment, public URL, incognito check, and GitHub publishing**: **Pending**. No deployment or repository publication was performed.

## Backend Automated Tests (`cd backend; mvn test -B`)
- **Status**: **PASSED** (0 failures, 0 errors, exit code 0)
- **Date**: 2026-12-25
- **Results**:
  - `AiGuardrailsTest`: 3/3 passed (deterministic moderation, prompt injection filter, numeric claim validation)
  - `CricketUtilsTest`: 3/3 passed (base-6 overs formatting, CRR/RRR math, all 9 prediction scoring combinations)
  - `KrikbuzzIntegrationTest`: 1/1 end-to-end Spring Boot MockMvc workflow passed against isolated H2 MySQL-mode database with Flyway migrations:
    - `GET /api/health` → `200 {"status":"ok"}`
    - `POST /api/auth/signup` → `201` (fan role, no `passwordHash`)
    - Duplicate signup → `409 Conflict`
    - Invalid login → `401 Unauthorized`
    - Fan accessing `POST /api/matches/demo/simulate` → `403 Forbidden`
    - Admin login + `simulate {"balls":1}` → `200 OK`
    - Locked over prediction → `409 Conflict`
    - Upcoming over prediction → `201 Created`
    - Duplicate prediction → `409 Conflict`
    - Over completion scoring + `GET /api/matches/demo/leaderboard` → `200 OK`
    - `GET /api/matches/demo/balls?since=2` → strictly ascending `seq`, `type:"ball"`
    - `POST /api/matches/demo/ask` grounded answer + unsupported refusal
    - `POST /api/matches/demo/chat` abusive message → `422 Unprocessable Entity`
    - `POST /api/matches/demo/chat` 5 messages allowed, 6th within 10s → `429 Too Many Requests`

## Blocked / Pending Live Verification
- **MySQL 8.0 Docker startup**: Not tested; requires a running Docker daemon and configured isolated DB credentials.
- **Google Gemini live API call**: Blocked awaiting `GEMINI_API_KEY` environment variable (real HTTP provider implemented in `GeminiAiProvider.java`).
- **50-client live WebSocket load test**: Script ready at `tests/load/ws-load-test.mjs`; execute once backend is running.
- **Docker Compose / Public Deployment**: Docker Desktop daemon was not running locally; hosting credentials required for public URL.
