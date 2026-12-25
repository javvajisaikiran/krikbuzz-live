# WebSocket Replay & Reconnect Recovery

```mermaid
sequenceDiagram
    participant C as Client (cursor=100)
    participant H as MatchWebSocketHandler
    participant B as MatchEventBroadcaster
    participant DB as MySQL

    C->>H: Connect /ws?matchId=demo&since=100
    H->>B: Register session (replaying=true)
    H->>DB: SELECT MAX(seq) -> hwm=103
    H->>DB: SELECT * FROM balls WHERE seq > 100 ORDER BY seq ASC
    Note over B,C: Live ball 104 arrives -> buffered in replayBuffer
    H->>C: Send replay balls 101, 102, 103
    H->>C: Drain buffer (ball 104), switch replaying=false
    B->>C: Live ball 105...
```

## Guarantees
1. **No missing balls**: Client is registered BEFORE querying the database, so any live delivery committed during replay is buffered.
2. **No duplicates**: Both server (`lastBallSeq`) and client (`seenSeqs` + `seqRef`) deduplicate by `seq`.
3. **No out-of-order deliveries**: Replay balls are fetched `ORDER BY seq ASC`; buffered live balls are sorted by `seq` before draining.
4. **Slow-client protection**: Per-client bounded `ArrayBlockingQueue` (default 256) prevents a stalled socket from blocking broadcasts to other fans.
5. **Exponential backoff + jitter**: `useMatchSocket` reconnects automatically with capped backoff (`1s → 2s → 4s → ... → 15s`) + random jitter and restores `since=<lastSeq>` from `localStorage`.
