package com.krikbuzz.live.websocket;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.connection.Message;
import org.springframework.data.redis.connection.MessageListener;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.Map;

@Component
@ConditionalOnProperty(name = "krikbuzz.redis.enabled", havingValue = "true")
public class RedisEventBridge implements MessageListener {
    private static final Logger log = LoggerFactory.getLogger(RedisEventBridge.class);
    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;
    private final String channelPrefix;
    private MatchEventBroadcaster broadcaster;

    public RedisEventBridge(StringRedisTemplate redisTemplate, ObjectMapper objectMapper,
                            @Value("${krikbuzz.redis.channel-prefix:krikbuzz:events}") String channelPrefix) {
        this.redisTemplate = redisTemplate; this.objectMapper = objectMapper; this.channelPrefix = channelPrefix;
    }

    public void attachBroadcaster(MatchEventBroadcaster b) { this.broadcaster = b; }
    public String getChannelPattern() { return channelPrefix + ":*"; }

    public void publish(String matchId, String type, long seq, String payloadJson) {
        try {
            String env = objectMapper.writeValueAsString(Map.of("matchId", matchId, "type", type, "seq", seq, "payload", payloadJson));
            redisTemplate.convertAndSend(channelPrefix + ":" + matchId, env);
        } catch (Exception ex) {
            log.warn("Redis publish failed; delivering locally: {}", ex.getMessage());
            if (broadcaster != null) broadcaster.deliverLocally(matchId, type, seq, payloadJson);
        }
    }

    @Override
    public void onMessage(Message message, byte[] pattern) {
        if (broadcaster == null) return;
        try {
            JsonNode root = objectMapper.readTree(new String(message.getBody(), StandardCharsets.UTF_8));
            broadcaster.deliverLocally(root.path("matchId").asText(), root.path("type").asText(),
                    root.path("seq").asLong(0L), root.path("payload").asText());
        } catch (Exception ex) { log.warn("Failed to process Redis event: {}", ex.getMessage()); }
    }
}
