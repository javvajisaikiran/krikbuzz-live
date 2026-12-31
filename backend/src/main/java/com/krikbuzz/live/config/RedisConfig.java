package com.krikbuzz.live.config;

import com.krikbuzz.live.websocket.MatchEventBroadcaster;
import com.krikbuzz.live.websocket.RedisEventBridge;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.connection.RedisStandaloneConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.listener.PatternTopic;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;

@Configuration
@ConditionalOnProperty(name = "krikbuzz.redis.enabled", havingValue = "true")
public class RedisConfig {
    @Bean
    public LettuceConnectionFactory redisConnectionFactory(
            @Value("${spring.data.redis.host:krikbuzz-redis}") String host,
            @Value("${spring.data.redis.port:6380}") int port,
            @Value("${spring.data.redis.password:}") String password) {
        RedisStandaloneConfiguration cfg = new RedisStandaloneConfiguration(host, port);
        if (password != null && !password.isBlank()) cfg.setPassword(password);
        return new LettuceConnectionFactory(cfg);
    }
    @Bean public StringRedisTemplate stringRedisTemplate(RedisConnectionFactory f) { return new StringRedisTemplate(f); }
    @Bean
    public RedisMessageListenerContainer redisMessageListenerContainer(
            RedisConnectionFactory f, RedisEventBridge bridge, MatchEventBroadcaster broadcaster) {
        bridge.attachBroadcaster(broadcaster);
        RedisMessageListenerContainer c = new RedisMessageListenerContainer();
        c.setConnectionFactory(f);
        c.addMessageListener(bridge, new PatternTopic(bridge.getChannelPattern()));
        return c;
    }
}
