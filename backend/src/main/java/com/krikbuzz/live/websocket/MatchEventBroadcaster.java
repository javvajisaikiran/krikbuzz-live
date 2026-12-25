package com.krikbuzz.live.websocket;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.krikbuzz.live.dto.MatchDtos.BallEventDto;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Map;
import java.util.concurrent.*;

@Component
public class MatchEventBroadcaster {
    private static final Logger log = LoggerFactory.getLogger(MatchEventBroadcaster.class);
    private final ConcurrentHashMap<String, ConcurrentHashMap<String, ClientSession>> matchSessions = new ConcurrentHashMap<>();
    private final ObjectMapper objectMapper;
    private final ExecutorService flushExecutor = Executors.newVirtualThreadPerTaskExecutor();
    private final int maxQueueSize;
    private final RedisEventBridge redisEventBridge;

    public MatchEventBroadcaster(
            ObjectMapper objectMapper,
            @Value("${krikbuzz.websocket.max-queue-size:256}") int maxQueueSize,
            @Autowired(required = false) RedisEventBridge redisEventBridge) {
        this.objectMapper = objectMapper;
        this.maxQueueSize = maxQueueSize;
        this.redisEventBridge = redisEventBridge;
    }

    public int getMaxQueueSize() { return maxQueueSize; }

    public void register(ClientSession client) {
        matchSessions.computeIfAbsent(client.getMatchId(), k -> new ConcurrentHashMap<>()).put(client.getId(), client);
    }

    public void unregister(ClientSession client) {
        ConcurrentHashMap<String, ClientSession> sessions = matchSessions.get(client.getMatchId());
        if (sessions != null) {
            sessions.remove(client.getId());
            if (sessions.isEmpty()) matchSessions.remove(client.getMatchId(), sessions);
        }
        client.close();
    }

    public int getConnectedClientCount(String matchId) {
        ConcurrentHashMap<String, ClientSession> s = matchSessions.get(matchId);
        return s == null ? 0 : s.size();
    }

    public int getTotalConnectedClientCount() {
        return matchSessions.values().stream().mapToInt(Map::size).sum();
    }

    public void broadcastBall(BallEventDto ball) { publishEvent(ball.matchId(), "ball", ball.seq(), ball); }
    public void broadcastEvent(String matchId, String type, long seq, Object payloadObj) { publishEvent(matchId, type, seq, payloadObj); }

    private void publishEvent(String matchId, String type, long seq, Object payloadObj) {
        try {
            String json = objectMapper.writeValueAsString(payloadObj);
            if (redisEventBridge != null) redisEventBridge.publish(matchId, type, seq, json);
            else deliverLocally(matchId, type, seq, json);
        } catch (Exception ex) {
            log.error("Failed to broadcast {} event for match {}", type, matchId, ex);
        }
    }

    public void deliverLocally(String matchId, String type, long seq, String json) {
        ConcurrentHashMap<String, ClientSession> sessions = matchSessions.get(matchId);
        if (sessions == null || sessions.isEmpty()) return;
        for (ClientSession client : sessions.values()) {
            if (client.isClosed()) { unregister(client); continue; }
            client.deliverLiveEvent(type, seq, json);
            flushExecutor.execute(client::drainOutbound);
        }
    }

    public void flushClient(ClientSession client) { flushExecutor.execute(client::drainOutbound); }

    @Scheduled(fixedDelayString = "${krikbuzz.websocket.heartbeat-interval-ms:25000}")
    public void sendHeartbeats() {
        if (matchSessions.isEmpty()) return;
        String pingJson;
        try { pingJson = objectMapper.writeValueAsString(Map.of("type", "heartbeat", "timestamp", Instant.now().toString())); }
        catch (Exception ex) { return; }
        long cutoff = System.currentTimeMillis() - 120_000L;
        for (ConcurrentHashMap<String, ClientSession> sessions : matchSessions.values()) {
            for (ClientSession client : sessions.values()) {
                if (client.isClosed() || client.getLastActivityMs() < cutoff) unregister(client);
                else { client.enqueueRaw(pingJson); flushExecutor.execute(client::drainOutbound); }
            }
        }
    }
}
