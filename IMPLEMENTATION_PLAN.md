# Krikbuzz Live — Implementation Plan

## Architecture Overview
Monorepo containing:
- **Backend (`backend/`)**: Java 21, Spring Boot 3.4.5, Spring Security (JWT + BCrypt + RBAC), Spring Data JPA, Flyway (MySQL 8.0), Native Spring WebSocket (`/ws?matchId=<id>&since=<seq>`), Optional Redis Pub/Sub & shared rate limiting, Google Gemini AI integration with deterministic grounding guardrails.
- **Frontend (`frontend/`)**: React 18/19 + Vite + Tailwind CSS + React Router + Axios + Native WebSocket API with exponential backoff & seq replay cursor + Lucide icons + Recharts + React Hot Toast + PWA manifest/service worker + Voice Ask the Match.
- **Infrastructure (`docker-compose.yml`, `docker-compose.scale.yml`, `nginx/`)**: MySQL 8.0, Redis 7, 1 or 2 backend instances, frontend build, Nginx reverse proxy with WebSocket upgrade headers.
- **Testing & Tooling (`tests/`, `postman/`, `scripts/`, `docs/`)**: JUnit 5/Mockito/Spring Boot tests, native WebSocket 50-client latency & reconnect load script, API contract verifier, Postman collection, full documentation with Mermaid diagrams.

## Execution Phases
1. **Phase 1 — Environment & Project Setup**: Complete (workspace verified, Git initialized, directory structure, `.env.example`, Flyway migrations).
2. **Phase 2 — Authentication & RBAC**: Complete (signup/login, BCrypt, JWT, fan/admin roles, AdminBootstrap).
3. **Phase 3 — Cricket Engine & Simulator**: Complete (entities, India vs Australia T20 demo match, continuous 3s simulator, overs/RR/extras/strike rotation/innings transitions/auto-cycle, monotonic seq & global innings ID, DB restart recovery).
4. **Phase 4 — Native WebSocket & Replay**: Complete (high-water mark, replay buffering, ordered drain, bounded outbound queue, heartbeat, Redis Pub/Sub bridge).
5. **Phase 5 — Predictions & Leaderboard**: Complete (next-over window, locking on first ball including illegal, duplicate rejection, 10/3/0 scoring, deterministic tie-breaking, void incomplete over).
6. **Phase 6 — Fan Chat**: Complete (persistence, real-time WS broadcast, rolling 5-in-10s rate limit HTTP 429, layered deterministic + AI moderation HTTP 422).
7. **Phase 7 — AI Integration**: Complete (Gemini provider + optional Groq/OpenRouter fallback, async non-blocking commentary, grounded Ask the Match with numeric validator & refusal, innings summaries).
8. **Phase 8 — React Frontend & Bonus UX**: In progress.
9. **Phase 9 — Testing & Verification**: Backend `mvn test` running now; frontend build/tests, 50-client WS load test, contract test next.
10. **Phase 10 — Redis Scaling (G1)**: `docker-compose.scale.yml` + Nginx upstream config.
11. **Phase 11 — Bonus Features**: PWA manifest/service worker, Web Push opt-in/preferences UI, Voice Ask the Match.
12. **Phase 12 — Deployment & Documentation**: README, docs with Mermaid diagrams, Postman collection, scripts, GitHub Actions CI.
