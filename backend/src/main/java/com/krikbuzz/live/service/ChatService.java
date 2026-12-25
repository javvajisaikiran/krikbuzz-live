package com.krikbuzz.live.service;

import com.krikbuzz.live.ai.AiService;
import com.krikbuzz.live.dto.ChatDtos.*;
import com.krikbuzz.live.entity.ChatMessage;
import com.krikbuzz.live.exception.ApiException;
import com.krikbuzz.live.repository.ChatMessageRepository;
import com.krikbuzz.live.repository.MatchRepository;
import com.krikbuzz.live.security.CustomUserPrincipal;
import com.krikbuzz.live.websocket.MatchEventBroadcaster;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class ChatService {
    private final ChatMessageRepository chatRepository;
    private final MatchRepository matchRepository;
    private final AiService aiService;
    private final MatchEventBroadcaster broadcaster;
    private final StringRedisTemplate redisTemplate;
    private final int maxMessages;
    private final int windowSeconds;
    private final int maxLength;
    private final ConcurrentHashMap<Long, Deque<Long>> userTimestamps = new ConcurrentHashMap<>();

    public ChatService(ChatMessageRepository chatRepository, MatchRepository matchRepository, AiService aiService,
                       MatchEventBroadcaster broadcaster, @Autowired(required = false) StringRedisTemplate redisTemplate,
                       @Value("${krikbuzz.chat.max-messages:5}") int maxMessages,
                       @Value("${krikbuzz.chat.window-seconds:10}") int windowSeconds,
                       @Value("${krikbuzz.chat.max-length:300}") int maxLength) {
        this.chatRepository = chatRepository; this.matchRepository = matchRepository; this.aiService = aiService;
        this.broadcaster = broadcaster; this.redisTemplate = redisTemplate;
        this.maxMessages = maxMessages; this.windowSeconds = windowSeconds; this.maxLength = maxLength;
    }

    @Transactional
    public ChatMessageDto postMessage(String matchId, CustomUserPrincipal principal, ChatRequest req) {
        if (!matchRepository.existsById(matchId))
            throw new ApiException(HttpStatus.NOT_FOUND, "MATCH_NOT_FOUND", "Match not found");
        String text = req.text() == null ? "" : req.text().trim();
        if (text.isEmpty()) throw new ApiException(HttpStatus.BAD_REQUEST, "EMPTY_MESSAGE", "Message cannot be empty");
        if (text.length() > maxLength) throw new ApiException(HttpStatus.BAD_REQUEST, "MESSAGE_TOO_LONG", "Max " + maxLength + " chars");
        if (!allowRateLimit(principal.getId()))
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "RATE_LIMIT_EXCEEDED",
                    "Rate limit exceeded: max " + maxMessages + " messages per " + windowSeconds + " seconds");

        ModerationResult mod = aiService.moderateChatMessage(text);
        if (!mod.allowed()) {
            ChatMessage b = new ChatMessage();
            b.setUserId(principal.getId()); b.setMatchId(matchId); b.setUserName(principal.getName());
            b.setMessage(text); b.setModerationStatus("BLOCKED"); b.setModerationReason(mod.reason());
            chatRepository.save(b);
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "MESSAGE_BLOCKED",
                    mod.reason() != null ? mod.reason() : "Message blocked by moderation");
        }
        ChatMessage saved = new ChatMessage();
        saved.setUserId(principal.getId()); saved.setMatchId(matchId); saved.setUserName(principal.getName());
        saved.setMessage(text); saved.setModerationStatus("APPROVED");
        ChatMessageDto dto = toDto(chatRepository.save(saved));
        broadcaster.broadcastEvent(matchId, "chat", 0L, Map.of("type", "chat", "message", dto));
        return dto;
    }

    @Transactional(readOnly = true)
    public ChatHistoryResponse getHistory(String matchId) {
        List<ChatMessage> recent = new ArrayList<>(chatRepository.findTop100ByMatchIdAndModerationStatusOrderByCreatedAtDesc(matchId, "APPROVED"));
        Collections.reverse(recent);
        return new ChatHistoryResponse(recent.stream().map(this::toDto).toList());
    }

    public boolean allowRateLimit(Long userId) {
        long now = System.currentTimeMillis();
        if (redisTemplate != null) {
            try {
                String key = "krikbuzz:ratelimit:chat:" + userId;
                redisTemplate.opsForZSet().removeRangeByScore(key, 0, now - windowSeconds * 1000L);
                Long cnt = redisTemplate.opsForZSet().zCard(key);
                if (cnt != null && cnt >= maxMessages) return false;
                redisTemplate.opsForZSet().add(key, now + "-" + UUID.randomUUID(), now);
                redisTemplate.expire(key, Duration.ofSeconds(windowSeconds + 2L));
                return true;
            } catch (Exception ignored) {}
        }
        Deque<Long> q = userTimestamps.computeIfAbsent(userId, k -> new ArrayDeque<>());
        synchronized (q) {
            long cutoff = now - windowSeconds * 1000L;
            while (!q.isEmpty() && q.peekFirst() <= cutoff) q.pollFirst();
            if (q.size() >= maxMessages) return false;
            q.addLast(now);
            return true;
        }
    }

    private ChatMessageDto toDto(ChatMessage m) {
        return new ChatMessageDto(m.getId(), m.getUserId(), m.getUserName(), m.getMatchId(), m.getMessage(), m.getCreatedAt());
    }
}
