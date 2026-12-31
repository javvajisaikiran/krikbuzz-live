# Architecture — Krikbuzz Live

## 1. System Architecture Diagram

### Port and database isolation

```mermaid
flowchart LR
    subgraph Krikbuzz["Krikbuzz Live (isolated project)"]
        Browser["Browser / React\nlocalhost:5173"]
        API["Spring Boot API + WebSocket\nlocalhost:5000"]
        DB[("Dedicated MySQL schema\nkrikbuzz_db")]
        Cache[("Private Redis service\nCompose network only")]
        Browser -->|REST + WebSocket| API
        API --> DB
        API --> Cache
    end
    subgraph Existing["Existing microservices project (not accessed)"]
        Reserved["Reserved application ports\n8080-8084, 8761"]
        OtherDB[("productdb, userdb,\norderdb, paymentdb")]
    end
    Krikbuzz -. no shared ports, DB credentials,\ncontainers, networks, or volumes .-> Existing
```

Host-facing defaults are configurable (`FRONTEND_PORT=5173`, `BACKEND_PORT=5000`). Verify availability before startup and choose a free, non-reserved override if necessary. MySQL and Redis are not published from Compose to host ports. The existing local H2 file name and the dedicated MySQL schema are preserved.

### Component architecture

```mermaid
flowchart TB
    subgraph Frontend["React frontend"]
        Pages["Live match, scorecard, predictions,\nleaderboard, chat, Ask the Match"]
        Auth["AuthContext + protected routes"]
        APIClient["Axios API client"]
        Socket["useMatchSocket\nreconnect + sequence cursor"]
        Pages --> APIClient
        Pages --> Socket
        Pages --> Auth
    end
    subgraph Backend["Spring Boot backend"]
        Filter["JWT filter + role authorization"]
        Controllers["REST controllers"]
        Services["Auth / Match / Prediction / Chat services"]
        Simulator["Scheduled cricket simulator"]
        WebSocket["WebSocket handler + broadcaster"]
        AI["AI provider + deterministic guardrails"]
        Controllers --> Filter
        Controllers --> Services
        Services --> AI
        Simulator --> Services
        Simulator --> WebSocket
    end
    Pages --> Controllers
    Socket <--> WebSocket
    Services --> MySQL[("MySQL / H2 persistence")]
    WebSocket <--> Redis[("Optional Redis Pub/Sub")]
    AI --> Provider["Gemini or configured fallback"]
```

```mermaid
flowchart TB
    subgraph ClientLayer["Client Layer (Browser / Mobile PWA)"]
        SPA["React 18 + Vite + Tailwind SPA"]
        SW["Service Worker + Local Scorecard Cache"]
        WSClient["Native WebSocket Client\n(useMatchSocket: seq cursor + backoff)"]
    end

    subgraph Edge["Edge / Reverse Proxy"]
        Nginx["Nginx\n(/api/ -> REST, /ws -> Upgrade, / -> SPA)"]
    end

    subgraph BackendCluster["Spring Boot 3.4.5 Backend (Java 21)"]
        API["REST Controllers\n(Auth, Match, Prediction, Chat, AI, Admin)"]
        Sec["Spring Security\n(JWT Filter + BCrypt + RBAC)"]
        Sim["CricketSimulatorService\n(TransactionTemplate + Leader Lock)"]
        WS["MatchWebSocketHandler\n& MatchEventBroadcaster"]
        AI["AiService & AiGuardrails\n(Async Commentary, Grounded Q&A, Moderation)"]
    end

    subgraph DataLayer["Data & Messaging Layer"]
        MySQL[("MySQL 8.0 (krikbuzz_db)\nAuthoritative Source of Truth")]
        Redis[("Redis 7 (Optional / G1 Scale)\nPub/Sub, Leader Lock, Shared Rate Limit")]
    end

    subgraph ExternalAI["External AI Provider"]
        Gemini["Google Gemini API\n(Optional Groq / OpenRouter Fallback)"]
    end

    SPA -->|REST + Bearer JWT| Nginx
    WSClient <-->|WS /ws?matchId=demo&since=seq| Nginx
    SPA -. Offline fallback .-> SW
    Nginx --> API
    Nginx --> WS
    API --> Sec
    API --> MySQL
    Sim --> MySQL
    Sim -->|Post-commit broadcast| WS
    Sim -. Async task .-> AI
    WS <--> Redis
    API <--> Redis
    AI --> MySQL
    AI -. REST HTTPS .-> Gemini
    AI -->|commentary_update| WS
```

---

## 2. Core Runtime Flows

### 2.1 Authentication & RBAC Flow

```mermaid
sequenceDiagram
    participant U as User / Browser
    participant A as AuthController
    participant S as AuthService
    participant DB as MySQL (users)
    participant J as JwtService

    U->>A: POST /api/auth/signup {name, email, password}
    A->>S: Validate DTO (@Valid)
    S->>DB: Check unique email (lower-cased)
    S->>DB: INSERT role='fan', BCrypt(password)
    S->>J: Sign HS384 JWT (sub=id, email, name, role)
    J-->>U: 201 {token, user} (never returns passwordHash)

    U->>A: POST /api/matches/demo/simulate (Bearer fanToken)
    A-->>U: 403 Forbidden (requires ROLE_ADMIN)
```

### 2.2 Ball Generation, Persistence & Non-Blocking AI Commentary

```mermaid
sequenceDiagram
    participant Sch as SimulatorScheduler (3s)
    participant L as SimulatorLeadershipService
    participant Sim as CricketSimulatorService
    participant DB as MySQL
    participant B as MatchEventBroadcaster
    participant AI as AiService (@Async)
    participant G as Gemini API

    Sch->>L: tryAcquireOrRenew("sim-demo")
    L-->>Sch: Leadership granted
    Sch->>Sim: txTemplate.execute(generateNextBall)
    Sim->>DB: Lock match row (PESSIMISTIC_WRITE)
    Sim->>DB: INSERT ball (nextSeq, factual fallback commentary)
    Sim->>DB: UPDATE innings & matches.last_seq
    opt Over completed (6th legal ball)
        Sim->>DB: Score PENDING predictions (10/3/0)
        Sim->>B: Broadcast leaderboard update
    end
    DB-->>Sim: COMMIT
    Sim->>B: Broadcast "ball" event immediately
    Sim->>AI: Queue generateCommentaryAsync(matchId, seq)
    AI->>G: Send verified JSON delivery facts only
    G-->>AI: 1 concise commentary sentence
    AI->>DB: UPDATE balls SET commentary, source='AI', status='GENERATED'
    AI->>B: Broadcast "commentary_update" keyed by original seq
```

### 2.3 WebSocket Reconnect & Ordered Replay

```mermaid
sequenceDiagram
    participant C as Client (lastSeq=100)
    participant H as MatchWebSocketHandler
    participant B as MatchEventBroadcaster
    participant CS as ClientSession
    participant DB as MySQL (balls)

    C->>H: Connect /ws?matchId=demo&since=100
    H->>CS: Create session (replaying=true, lastBallSeq=100)
    H->>B: Register session BEFORE DB query
    H->>DB: SELECT MAX(seq) -> highWaterMark=103
    H->>DB: SELECT * FROM balls WHERE seq > 100 ORDER BY seq ASC
    Note over B,CS: Live ball 104 arrives during replay -> buffered in replayBuffer
    H->>CS: Enqueue replay balls 101, 102, 103
    H->>CS: completeReplayAndDrainBuffer() (sort & dedup -> send 104)
    Note over CS: replaying=false (live mode)
    B->>CS: Deliver live ball 105...
```

### 2.4 Prediction Submission, Scoring & Leaderboard

```mermaid
sequenceDiagram
    participant F as Fan
    participant C as PredictionController
    participant S as PredictionService
    participant DB as MySQL
    participant Sim as CricketSimulatorService
    participant WS as MatchEventBroadcaster

    F->>C: POST prediction {innings, over, bucket}
    C->>S: Validate request + authenticated fan
    S->>DB: Lock match; verify active innings and next unopened over
    S->>DB: Check one-prediction constraint; persist PENDING
    S->>WS: Publish prediction_update
    S-->>F: 201 prediction
    Sim->>DB: Persist each ball in sequence
    Sim->>S: Score completed over (six legal balls)
    S->>DB: Set actual runs and 10/3/0 points
    S->>WS: Publish updated leaderboard
    WS-->>F: leaderboard event
```

### 2.5 Grounded "Ask the Match" Guardrail Flow

```mermaid
flowchart LR
    Q["User Question"] --> PI{"Prompt Injection\nFilter?"}
    PI -->|Detected| R["Refusal:\nCannot answer from match data"]
    PI -->|Clean| I{"Supported Match\nIntent?"}
    I -->|No| R
    I -->|Yes| Calc["Deterministic Java Calc\nfrom MySQL balls & innings"]
    Calc --> T["Verified Fact Template"]
    T --> LLM{"Gemini Configured?"}
    LLM -->|No| Out["Return Verified Template\n(source: deterministic)"]
    LLM -->|Yes| Pol["LLM Rephrase (no new facts)"]
    Pol --> Val{"Numeric Claim Validator\n(all numbers in fact set?)"}
    Val -->|Pass| OutAI["Return Grounded Answer\n(source: gemini)"]
    Val -->|Fail| Out
```

### 2.6 Fan Chat Moderation and Broadcast

```mermaid
sequenceDiagram
    participant F as Authenticated Fan
    participant C as ChatController
    participant S as ChatService
    participant AI as AiService / moderation guardrails
    participant DB as MySQL
    participant WS as MatchEventBroadcaster
    participant Other as Fans connected to match

    F->>C: POST /api/matches/{id}/chat {text}
    C->>S: Validate bearer token, match and message
    S->>S: Enforce rolling 5 messages / 10 seconds
    S->>AI: Moderate message
    AI-->>S: Allowed or blocked
    alt blocked
        S-->>F: 422 Unprocessable Entity
    else allowed
        S->>DB: Persist approved message
        S->>WS: Broadcast chat event
        WS-->>Other: Realtime chat message
        S-->>F: 201 Created
    end
```

### 2.7 Horizontal Scaling Across Two Backend Instances (G1)

```mermaid
flowchart LR
    ClientsA["Fans (Group A)"] --> Nginx["Nginx (ip_hash + WS Upgrade)"]
    ClientsB["Fans (Group B)"] --> Nginx
    Nginx --> B1["backend-1 (Leader)"]
    Nginx --> B2["backend-2 (Follower)"]
    B1 -->|Commit ball| MySQL[("MySQL 8.0")]
    B2 -->|Replay reads| MySQL
    B1 -->|PUBLISH krikbuzz:events:demo| Redis[("Redis 7")]
    Redis -->|SUBSCRIBE| B1
    Redis -->|SUBSCRIBE| B2
    B1 -->|Broadcast| ClientsA
    B2 -->|Broadcast| ClientsB
```

### Docker deployment architecture (no public deployment verified)

```mermaid
flowchart LR
    Browser["Browser\nHTTP / WS"]
    subgraph Compose["Configured Docker Compose network"]
        Nginx["Nginx\nhost FRONTEND_PORT -> container 80"]
        Frontend["React static frontend"]
        Backend1["Spring Boot backend\ncontainer port 5000"]
        Backend2["Optional scaled backend\ncontainer port 5000"]
        MySQL[("Private MySQL\nkrikbuzz_db")]
        Redis[("Private Redis\nG1 only")]
        Nginx --> Frontend
        Nginx --> Backend1
        Nginx -. scaled configuration .-> Backend2
        Backend1 --> MySQL
        Backend1 <--> Redis
        Backend2 --> MySQL
        Backend2 <--> Redis
    end
    Browser -->|REST + WebSocket| Nginx
    Backend1 -. optional HTTPS API .-> AIProvider["Configured external AI provider"]
```

No hosting platform, production URL, TLS termination, or live deployment has been configured or verified. The diagram shows the repository's Compose configuration only.

---

## 3. Data Model

All tables are created and versioned via Flyway (`backend/src/main/resources/db/migration/V1__init_schema.sql` and `V2__seed_teams_players.sql`). MySQL 8.0 (`krikbuzz_db`) is the authoritative production store; the `local` profile runs H2 in MySQL compatibility mode for zero-setup demos.

```mermaid
erDiagram
    users {
        BIGINT id PK
        VARCHAR name
        VARCHAR email UK
        VARCHAR password_hash
        VARCHAR role
    }
    teams {
        BIGINT id PK
        VARCHAR name
        VARCHAR short_name UK
        VARCHAR primary_color
    }
    players {
        BIGINT id PK
        BIGINT team_id FK
        VARCHAR name
        VARCHAR playing_role
        INT batting_order
    }
    matches {
        VARCHAR id PK
        BIGINT team_a_id FK
        BIGINT team_b_id FK
        VARCHAR status
        BIGINT current_innings_id
        BIGINT last_seq
        INT overs_per_innings
    }
    innings {
        BIGINT id PK
        VARCHAR match_id FK
        BIGINT batting_team_id FK
        BIGINT bowling_team_id FK
        INT total_runs
        INT wickets
        INT legal_balls
        VARCHAR status
    }
    balls {
        BIGINT id PK
        VARCHAR match_id FK
        BIGINT seq UK
        BIGINT innings
        INT over_number
        INT total_runs
        BOOLEAN is_wicket
        BOOLEAN is_legal
    }
    predictions {
        BIGINT id PK
        BIGINT user_id FK
        VARCHAR match_id FK
        BIGINT innings
        INT over_number
        VARCHAR bucket
        INT points
        VARCHAR status
    }
    chat_messages {
        BIGINT id PK
        BIGINT user_id FK
        VARCHAR match_id FK
        VARCHAR message
        VARCHAR moderation_status
    }
    innings_summaries {
        BIGINT id PK
        VARCHAR match_id FK
        BIGINT innings
        TEXT summary_text
        TEXT highlights_json
    }
    simulator_locks {
        VARCHAR lock_name PK
        VARCHAR owner_id
        TIMESTAMP expires_at
    }
    users ||--o{ predictions : submits
    users ||--o{ chat_messages : posts
    teams ||--o{ players : has
    teams ||--o{ matches : participates
    matches ||--o{ innings : contains
    matches ||--o{ balls : records
    matches ||--o{ predictions : tracks
    matches ||--o{ chat_messages : hosts
    matches ||--o{ innings_summaries : summarizes
    teams ||--o{ innings : bats_or_bowls
```

### Table Schemas & Constraints

| Table | Columns (Key Types) | Primary / Foreign Keys | Unique Constraints & Indexes |
|---|---|---|---|
| `users` | `id BIGINT`, `name VARCHAR(100)`, `email VARCHAR(190)`, `password_hash VARCHAR(255)`, `role VARCHAR(20)`, `created_at TIMESTAMP` | `PK(id)` | `uk_users_email(email)` |
| `teams` | `id BIGINT`, `name VARCHAR(100)`, `short_name VARCHAR(16)`, `logo_ref VARCHAR(255)`, `primary_color VARCHAR(16)` | `PK(id)` | `uk_teams_short_name(short_name)` |
| `players` | `id BIGINT`, `team_id BIGINT`, `name VARCHAR(100)`, `playing_role VARCHAR(40)`, `batting_order INT` | `PK(id)`, `FK(team_id -> teams.id)` | `idx_players_team(team_id, batting_order)` |
| `matches` | `id VARCHAR(64)`, `title VARCHAR(160)`, `team_a_id`, `team_b_id`, `status VARCHAR(32)`, `current_innings_id BIGINT`, `current_innings_number INT`, `current_cycle INT`, `last_seq BIGINT`, `overs_per_innings INT`, `simulated BOOLEAN`, `result_summary VARCHAR(255)`, `created_at`, `updated_at` | `PK(id)`, `FK(team_a_id, team_b_id -> teams.id)` | Pessimistic row lock (`findByIdForUpdate`) serializes ball generation and prediction locking |
| `innings` | `id BIGINT`, `match_id VARCHAR(64)`, `innings_number INT`, `match_cycle INT`, `batting_team_id`, `bowling_team_id`, `total_runs`, `wickets`, `legal_balls`, `extras_total`, `wides`, `no_balls`, `byes`, `leg_byes`, `target INT`, `status`, `created_at`, `completed_at` | `PK(id)`, `FK(match_id -> matches.id)`, `FK(batting/bowling_team_id -> teams.id)` | `uk_innings_match_cycle_num(match_id, match_cycle, innings_number)`, `idx_innings_match(match_id, id)` |
| `balls` | `id BIGINT`, `match_id`, `seq BIGINT`, `innings BIGINT`, `innings_number INT`, `match_cycle INT`, `over_number INT`, `ball_number INT`, `striker`, `non_striker`, `bowler`, `batter_runs`, `extra_runs`, `extra_type`, `total_runs`, `is_wicket`, `wicket_type`, `dismissed_player`, `is_legal`, `commentary VARCHAR(500)`, `commentary_source`, `commentary_status`, `commentary_attempts`, `created_at` | `PK(id)`, `FK(match_id -> matches.id)` | `uk_balls_match_seq(match_id, seq)`, `idx_balls_match_innings_over`, `idx_balls_commentary_status` |
| `predictions` | `id BIGINT`, `user_id BIGINT`, `match_id VARCHAR(64)`, `innings BIGINT`, `over_number INT`, `bucket VARCHAR(16)`, `points INT`, `actual_runs INT`, `status VARCHAR(20)`, `created_at`, `scored_at` | `PK(id)`, `FK(user_id -> users.id)`, `FK(match_id -> matches.id)` | `uk_predictions_unique(user_id, match_id, innings, over_number)`, `idx_predictions_scoring`, `idx_predictions_user` |
| `chat_messages` | `id BIGINT`, `user_id BIGINT`, `match_id VARCHAR(64)`, `user_name VARCHAR(100)`, `message VARCHAR(500)`, `moderation_status VARCHAR(20)`, `moderation_reason VARCHAR(255)`, `created_at` | `PK(id)`, `FK(user_id -> users.id)`, `FK(match_id -> matches.id)` | `idx_chat_match_created(match_id, created_at)` |
| `innings_summaries` | `id BIGINT`, `match_id VARCHAR(64)`, `innings BIGINT`, `innings_number INT`, `summary_text TEXT`, `highlights_json TEXT`, `top_batter`, `top_bowler`, `created_at` | `PK(id)`, `FK(match_id -> matches.id)` | `uk_summaries_match_innings(match_id, innings)` |
| `simulator_locks` | `lock_name VARCHAR(64)`, `owner_id VARCHAR(128)`, `expires_at TIMESTAMP`, `updated_at TIMESTAMP` | `PK(lock_name)` | Lease-based fallback lock when Redis is disabled |

### Data Integrity Invariants
- **Monotonic sequence**: `balls.seq` strictly increases per match and **never resets** when the `demo` match cycles into a new game.
- **Globally unique innings ID**: `innings.id` auto-increments across cycles, preventing old predictions from colliding with new match cycles.
- **Base-6 cricket overs**: `legal_balls` is stored as an integer; overs are rendered as `(legal_balls / 6) + "." + (legal_balls % 6)` (e.g., `44` legal balls → `7.2` overs). Wides and no-balls add runs without incrementing `legal_balls`.
- **Single-prediction guarantee**: Enforced both in service logic (under match row lock) and by `uk_predictions_unique` in the database.

---

## 4. Key Architectural Trade-Offs

| Decision | Alternative Considered | Why Chosen | Cost / Trade-Off |
|---|---|---|---|
| **Native WebSocket (`/ws`)** | STOMP / Socket.IO | Required by the API contract; lower framing overhead; works directly with browser `WebSocket` and Node load scripts | Manual heartbeat, reconnect backoff, and custom event typing |
| **Write-before-broadcast (`TransactionTemplate`)** | Broadcast in-memory before DB commit | Guarantees every broadcast delivery is durably persisted for replay if a client disconnects immediately | Adds ~1–3 ms commit latency before fan-out |
| **MySQL replay + Redis Pub/Sub** | Redis Streams or Kafka | Simpler ops footprint for this scope; Redis handles fast cross-node fan-out while MySQL remains the single source of truth | Reconnect storms hit MySQL unless cached or rate-limited at the edge |
| **Per-client bounded `ArrayBlockingQueue` (256)** | Unbounded queues / synchronous socket sends | Prevents a slow or stalled fan socket from blocking broadcasts to all other connected clients | Slow clients are disconnected cleanly and recover via `?since=<lastSeq>` replay |
| **Async AI commentary (`commentary_update`)** | Inline synchronous LLM call during tick | Live score updates never wait on external LLM latency, timeouts, or 429 rate limits | Clients briefly see factual fallback commentary before AI replaces it in place |
| **Deterministic Ask the Match + numeric validator** | Free-form LLM over raw rows / text-to-SQL | Prevents hallucinated statistics and SQL-injection/prompt-injection attacks | Narrower phrasing than unrestricted chat, with explicit refusal for unsupported questions |
| **Layered chat moderation (deterministic + Gemini)** | LLM-only or regex-only | Deterministic checks block clear abuse instantly even if Gemini is unconfigured/down; Gemini catches nuanced harassment | Slight extra latency on benign chat messages when Gemini is enabled |
| **Redis lease lock + DB `simulator_locks` fallback** | Dedicated standalone simulator microservice | Keeps deployment simple (same image) while preventing duplicate ball generation across 2 backend instances | Each tick executes a lightweight lease check |
| **Clean Java 21 without Lombok** | Lombok annotations | Eliminates annotation-processor incompatibilities across JDK 21 and JDK 25 toolchains | Slightly more boilerplate getters/setters in entity classes |
| **Persistent H2 `local` profile (optional)** | Requiring MySQL up front | Enables instant local demo without external DB credentials; Flyway SQL stays compatible with both MySQL 8.0 and H2 MySQL-mode | Production/Docker deployments must use MySQL 8.0 (default profile) |

---

## 5. Related Documentation
- [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md) — Concise docs-folder architecture overview
- [`docs/WEBSOCKET_REPLAY.md`](docs/WEBSOCKET_REPLAY.md) — Deep dive into replay race-condition prevention
- [`docs/AI_GUARDRAILS.md`](docs/AI_GUARDRAILS.md) — Commentary, moderation, and grounding guardrails
- [`docs/WALKTHROUGH.md`](docs/WALKTHROUGH.md) — Technical walkthrough & 100k-fan capacity analysis
