# System Architecture — Krikbuzz Live

```mermaid
flowchart LR
    Client["React SPA + PWA (Native WS)"] --> Nginx["Nginx Reverse Proxy"]
    Nginx -->|/api/| B1["Spring Boot Backend #1"]
    Nginx -->|/ws| B1
    Nginx -->|/ws| B2["Spring Boot Backend #2 (G1 Scale)"]
    B1 --> MySQL[("MySQL 8.0 (Source of Truth)")]
    B2 --> MySQL
    B1 <--> Redis[("Redis Pub/Sub & Rate Limit")]
    B2 <--> Redis
    B1 -. Async .-> Gemini["Google Gemini API"]
```

## Local ports and data isolation

The default local frontend uses port `5173`; Spring Boot serves both REST and WebSocket traffic on `5000`. Vite proxies `/api` and `/ws` to the configured backend URL. In Docker, the frontend proxy is host-mapped to `FRONTEND_PORT`, the single backend is host-mapped to `BACKEND_PORT`, and MySQL/Redis remain private to the Compose network.

The application connects only to the dedicated `krikbuzz_db` schema using the `krikbuzz_app` account. The local H2 fallback retains its separate `krikbuzz_local` file. Compose uses project-scoped, separate persistent volumes for the single- and two-instance stacks. No connection is configured for `productdb`, `userdb`, `orderdb`, or `paymentdb`. Ports `8080`–`8084` and `8761` are reserved and must not be assigned to Krikbuzz Live.

## Database ER Diagram

```mermaid
erDiagram
    users ||--o{ predictions : submits
    users ||--o{ chat_messages : sends
    teams ||--o{ players : has
    matches ||--o{ innings : contains
    matches ||--o{ balls : records
    matches ||--o{ predictions : tracks
    matches ||--o{ chat_messages : hosts
    matches ||--o{ innings_summaries : summarizes
```

## Design Highlights
- **Write-before-broadcast**: Every delivery is committed in a MySQL transaction (`TransactionTemplate`) before being broadcast to WebSocket clients.
- **Monotonic sequence numbers**: `seq` never resets across demo match cycles; `innings.id` auto-increments globally so predictions across cycles never collide.
- **Single simulator leadership**: `SimulatorLeadershipService` uses a Redis lease lock when Redis is enabled, falling back to a pessimistic MySQL lock (`simulator_locks`).
- **Non-blocking AI**: Factual commentary is sent immediately with every ball; Gemini commentary runs asynchronously on a worker thread and sends a separate `commentary_update` keyed by `seq`.
