# Architecture — Krikbuzz Live

## 1. System Diagram

```mermaid
flowchart LR
    Client["React 18 + Vite + PWA\n(Native WebSocket API)"] --> Nginx["Nginx Reverse Proxy\n(/api/, /ws, SPA)"]
    Nginx --> B1["Spring Boot Backend #1\n(Java 21)"]
    Nginx -. G1 Scale .-> B2["Spring Boot Backend #2\n(Java 21)"]
    B1 --> MySQL[("MySQL 8.0 (krikbuzz_db)\nSource of Truth")]
    B2 --> MySQL
    B1 <--> Redis[("Redis 7\nPub/Sub & Rate Limit")]
    B2 <--> Redis
    B1 -. Async .-> Gemini["Google Gemini API\n(Optional Groq/OpenRouter Fallback)"]
```

## 2. Data Model

Schema managed by Flyway (`backend/src/main/resources/db/migration/V1__init_schema.sql` and `V2__seed_teams_players.sql`):

```mermaid
erDiagram
    users ||--o{ predictions : submits
    users ||--o{ chat_messages : posts
    teams ||--o{ players : rosters
    matches ||--o{ innings : has
    matches ||--o{ balls : logs
    matches ||--o{ predictions : scores
    matches ||--o{ chat_messages : hosts
    matches ||--o{ innings_summaries : summarizes
```

| Table | Purpose | Key Constraints & Indexes |
|---|---|---|
| `users` | Auth accounts (`fan` / `admin`) with BCrypt hashes | `PK(id)`, `UNIQUE(email)` |
| `teams` | Seeded teams (`IND`, `AUS`) | `PK(id)`, `UNIQUE(short_name)` |
| `players` | Batting/bowling lineups | `PK(id)`, `FK(team_id)`, `idx_players_team` |
| `matches` | Match state (`demo`), cycle, `last_seq`, status | `PK(id)`, `FK(team_a_id)`, `FK(team_b_id)` |
| `innings` | Globally increasing `id` across demo cycles, totals, extras, target | `PK(id)`, `UNIQUE(match_id, match_cycle, innings_number)` |
| `balls` | Persisted delivery log, commentary & AI status | `PK(id)`, `UNIQUE(match_id, seq)`, `idx_balls_match_innings_over` |
| `predictions` | Per-user over run-bucket predictions & points | `PK(id)`, `UNIQUE(user_id, match_id, innings, over_number)` |
| `chat_messages` | Approved & blocked fan chat messages | `PK(id)`, `FK(user_id)`, `idx_chat_match_created` |
| `innings_summaries` | Persisted post-innings summary & 3 highlights | `PK(id)`, `UNIQUE(match_id, innings)` |
| `simulator_locks` | Distributed leader lease fallback when Redis is disabled | `PK(lock_name)` |

## 3. Key Architectural Trade-Offs

| Decision | Trade-Off | Rationale |
|---|---|---|
| **Native WebSocket (`/ws`) vs STOMP / Socket.IO** | Less built-in broker abstraction; manual framing & heartbeat | Required by the mandatory API contract, lighter payload overhead, works with any standard browser/Node WebSocket client. |
| **Write-before-broadcast (`TransactionTemplate`)** | Slight extra commit latency (~1–3ms) before fan-out | Guarantees no client ever receives a ball that isn't durably persisted for reconnect replay. |
| **MySQL replay vs Redis Pub/Sub durability** | Replay queries hit MySQL on reconnect | Redis Pub/Sub is fire-and-forget; keeping MySQL as source of truth ensures zero lost deliveries across reconnects or node restarts. |
| **Async AI commentary (`commentary_update`)** | Commentary arrives slightly after the live score | Live scoring never blocks on external LLM latency or outages; factual fallback is shown immediately and upgraded in place by `seq`. |
| **Deterministic Ask the Match + numeric validator** | More constrained phrasing than free-form LLM answers | Eliminates hallucinated cricket statistics; LLM may phrase answers but cannot invent numbers. |
| **Global `innings.id` + monotonic `seq`** | `innings` integer grows across demo cycles | Prevents prediction collisions between match cycles while preserving the required `demo` match ID and monotonic delivery sequence. |
| **Single-leader simulator lock** | Requires Redis/DB lease check per tick | Prevents duplicate ball generation when running two backend instances in `docker-compose.scale.yml`. |

For deeper details, see [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md), [`docs/WEBSOCKET_REPLAY.md`](docs/WEBSOCKET_REPLAY.md), and [`docs/AI_GUARDRAILS.md`](docs/AI_GUARDRAILS.md).
