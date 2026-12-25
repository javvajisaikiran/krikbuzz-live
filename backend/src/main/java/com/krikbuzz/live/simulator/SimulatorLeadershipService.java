package com.krikbuzz.live.simulator;

import com.krikbuzz.live.entity.SimulatorLock;
import com.krikbuzz.live.repository.SimulatorLockRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

@Service
public class SimulatorLeadershipService {
    private final String instanceId = "node-" + UUID.randomUUID().toString().substring(0, 8);
    private final SimulatorLockRepository lockRepository;
    private final StringRedisTemplate redisTemplate;
    private final int lockTtlSeconds;

    public SimulatorLeadershipService(
            SimulatorLockRepository lockRepository,
            @Autowired(required = false) StringRedisTemplate redisTemplate,
            @Value("${krikbuzz.simulator.lock-ttl-seconds:15}") int lockTtlSeconds) {
        this.lockRepository = lockRepository; this.redisTemplate = redisTemplate;
        this.lockTtlSeconds = Math.max(5, lockTtlSeconds);
    }

    public String getInstanceId() { return instanceId; }

    @Transactional
    public boolean tryAcquireOrRenew(String lockName) {
        if (redisTemplate != null) {
            try {
                String key = "krikbuzz:lock:" + lockName;
                if (Boolean.TRUE.equals(redisTemplate.opsForValue().setIfAbsent(key, instanceId, Duration.ofSeconds(lockTtlSeconds)))) return true;
                if (instanceId.equals(redisTemplate.opsForValue().get(key))) {
                    redisTemplate.expire(key, Duration.ofSeconds(lockTtlSeconds)); return true;
                }
                return false;
            } catch (Exception ignored) {}
        }
        Instant now = Instant.now(), expires = now.plusSeconds(lockTtlSeconds);
        Optional<SimulatorLock> opt = lockRepository.findByLockNameForUpdate(lockName);
        if (opt.isEmpty()) { lockRepository.save(new SimulatorLock(lockName, instanceId, expires)); return true; }
        SimulatorLock l = opt.get();
        if (instanceId.equals(l.getOwnerId()) || l.getExpiresAt().isBefore(now)) {
            l.setOwnerId(instanceId); l.setExpiresAt(expires); l.setUpdatedAt(now);
            lockRepository.save(l); return true;
        }
        return false;
    }
}
