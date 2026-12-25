# Technical Walkthrough & Interview Preparation

## 1. How does a reconnecting fan receive missed balls?
- Client persists `lastSeq` after processing each `ball` message.
- On reconnect, it opens `/ws?matchId=demo&since=<lastSeq>`.
- `MatchWebSocketHandler` registers the `ClientSession` in `replaying=true` mode **before** querying MySQL, records a `highWaterMark`, replays all deliveries `> since` up to `highWaterMark` in ascending order, drains live deliveries buffered during replay (deduplicated and sorted), and transitions atomically to live mode.

## 2. How do you stop AI from inventing statistics?
- Java backend calculates all numerical stats directly from persisted `balls` and `innings`.
- `AiService.askMatch` uses verified deterministic templates and checks any LLM-rephrased response through `AiGuardrails.validateNumericClaims(answer, allowedNumbers)`.
- Unverified numbers trigger fallback to the deterministic answer. Prompt-injection inputs and unsupported questions are refused.

## 3. What breaks first at 100,000 concurrent fans?
- **Assumptions**: ~2 KB JSON per ball every 3s, ~64 KB heap/kernel buffer per idle WS connection.
- **Bottlenecks**:
  1. Single-JVM socket memory & OS file descriptors (~6.4 GB RAM for 100k connections before GC overhead).
  2. Outbound bandwidth (~66 MB/s egress for 100k × 2 KB / 3s — saturates a single 500 Mbps link).
  3. Reconnect storms querying `GET /api/matches/demo/balls?since=...` against MySQL simultaneously.
- **Mitigation**: Horizontal WS gateway fleet behind Nginx/ALB, Redis Pub/Sub (or Kafka/NATS) fan-out, jittered exponential backoff on clients, bounded replay windows with snapshot caching, and a single dedicated simulator leader.

## Key Interview Q&A Highlights
1. **Why native WebSocket instead of Socket.IO/STOMP?** Required by the contract, lower framing overhead, works with any standard WS client.
2. **Why `TransactionTemplate` in `CricketSimulatorService`?** Avoids Spring `@Transactional` self-invocation bypass and guarantees MySQL commit happens strictly before WebSocket broadcast.
3. **Why base-6 overs formatting?** Cricket overs are not decimal (`44` legal balls = `7.2`, not `7.33`).
4. **Why separate `innings.id` from `innings_number`?** Predictions remain globally unique across demo match cycles while the `demo` match ID never changes.
5. **Why `422` for moderation and `429` for rate limit?** `422 Unprocessable Entity` distinguishes content-policy rejection from `429 Too Many Requests` throttling.
