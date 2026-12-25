package com.krikbuzz.live.websocket;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.krikbuzz.live.dto.MatchDtos.BallEventDto;
import com.krikbuzz.live.repository.BallRepository;
import com.krikbuzz.live.service.MatchService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.*;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class MatchWebSocketHandler extends TextWebSocketHandler {
    private static final Logger log = LoggerFactory.getLogger(MatchWebSocketHandler.class);
    private final MatchEventBroadcaster broadcaster;
    private final MatchService matchService;
    private final BallRepository ballRepository;
    private final ObjectMapper objectMapper;
    private final ConcurrentHashMap<String, ClientSession> sessionsById = new ConcurrentHashMap<>();

    public MatchWebSocketHandler(MatchEventBroadcaster broadcaster, MatchService matchService,
                                 BallRepository ballRepository, ObjectMapper objectMapper) {
        this.broadcaster = broadcaster; this.matchService = matchService;
        this.ballRepository = ballRepository; this.objectMapper = objectMapper;
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        String matchId = extractQueryParam(session.getUri(), "matchId", "demo");
        long since = parseLong(extractQueryParam(session.getUri(), "since", "0"), 0L);

        ClientSession client = new ClientSession(session, matchId, since, broadcaster.getMaxQueueSize());
        sessionsById.put(session.getId(), client);
        broadcaster.register(client);

        try {
            long hwm = ballRepository.findMaxSeqByMatchId(matchId);
            client.setReplayHighWaterMark(hwm);
            client.enqueueRaw(objectMapper.writeValueAsString(Map.of(
                    "type", "connected", "matchId", matchId, "since", since,
                    "highWaterMark", hwm, "timestamp", Instant.now().toString())));
            if (since < hwm) {
                List<BallEventDto> missed = matchService.getBallsSince(matchId, since);
                for (BallEventDto ball : missed) {
                    if (ball.seq() <= hwm) client.sendReplayBall(ball.seq(), objectMapper.writeValueAsString(ball));
                }
            }
            client.completeReplayAndDrainBuffer();
            broadcaster.flushClient(client);
        } catch (Exception ex) {
            log.error("WebSocket replay handshake failed for {}", session.getId(), ex);
            broadcaster.unregister(client);
            sessionsById.remove(session.getId());
        }
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) {
        ClientSession client = sessionsById.get(session.getId());
        if (client == null) return;
        client.touch();
        if (message.getPayload() != null && message.getPayload().contains("\"ping\"")) {
            try {
                client.enqueueRaw(objectMapper.writeValueAsString(Map.of("type", "pong", "timestamp", Instant.now().toString())));
                broadcaster.flushClient(client);
            } catch (Exception ignored) {}
        }
    }

    @Override public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        ClientSession c = sessionsById.remove(session.getId());
        if (c != null) broadcaster.unregister(c);
    }

    @Override public void handleTransportError(WebSocketSession session, Throwable exception) {
        ClientSession c = sessionsById.remove(session.getId());
        if (c != null) broadcaster.unregister(c);
    }

    private String extractQueryParam(URI uri, String key, String defaultVal) {
        if (uri == null) return defaultVal;
        String val = UriComponentsBuilder.fromUri(uri).build().getQueryParams().getFirst(key);
        return (val == null || val.isBlank()) ? defaultVal : val.trim();
    }

    private long parseLong(String v, long d) {
        try { return Math.max(0L, Long.parseLong(v)); } catch (NumberFormatException e) { return d; }
    }
}
