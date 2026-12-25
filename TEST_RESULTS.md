# Test Results — Krikbuzz Live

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
- **MySQL 8.0 live database startup**: Blocked awaiting local `root` MySQL password (service `MySQL80` is running on port `3306`).
- **Google Gemini live API call**: Blocked awaiting `GEMINI_API_KEY` environment variable (real HTTP provider implemented in `GeminiAiProvider.java`).
- **50-client live WebSocket load test**: Script ready at `tests/load/ws-load-test.mjs`; execute once backend is running with MySQL credentials.
- **Docker Compose / Public Deployment**: Docker Desktop daemon was not running locally; hosting credentials required for public URL.
