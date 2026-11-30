package com.chatapp.service;

import java.time.Duration;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

/**
 * Redis-backed presence tracker using TTL keys ("presence:user:{id}") and an index set.
 * TTL ensures crashed tabs automatically drop offline even without a clean disconnect frame.
 */
@Service
@ConditionalOnProperty(name = "app.presence.redis-enabled", havingValue = "true", matchIfMissing = true)
public class RedisPresenceService implements PresenceService {

    private static final Logger log = LoggerFactory.getLogger(RedisPresenceService.class);
    static final String USER_KEY_PREFIX = "presence:user:";
    static final String ONLINE_SET_KEY = "presence:online_users";

    private final StringRedisTemplate redisTemplate;
    private final Duration ttl;

    public RedisPresenceService(
        StringRedisTemplate redisTemplate,
        @Value("${app.presence.ttl-seconds:60}") long ttlSeconds
    ) {
        this.redisTemplate = redisTemplate;
        this.ttl = Duration.ofSeconds(ttlSeconds);
    }

    @Override
    public void markOnline(Long userId) {
        try {
            String key = userKey(userId);
            redisTemplate.opsForValue().set(key, "1", ttl);
            redisTemplate.opsForSet().add(ONLINE_SET_KEY, userId.toString());
        } catch (Exception ex) {
            log.warn("Redis unavailable while marking user {} online: {}", userId, ex.getMessage());
        }
    }

    @Override
    public void markOffline(Long userId) {
        try {
            redisTemplate.delete(userKey(userId));
            redisTemplate.opsForSet().remove(ONLINE_SET_KEY, userId.toString());
        } catch (Exception ex) {
            log.warn("Redis unavailable while marking user {} offline: {}", userId, ex.getMessage());
        }
    }

    @Override
    public boolean isOnline(Long userId) {
        try {
            return Boolean.TRUE.equals(redisTemplate.hasKey(userKey(userId)));
        } catch (Exception ex) {
            log.warn("Redis unavailable while checking user {} presence: {}", userId, ex.getMessage());
            return false;
        }
    }

    @Override
    public Set<Long> getOnlineUserIds() {
        try {
            Set<String> members = redisTemplate.opsForSet().members(ONLINE_SET_KEY);
            if (members == null || members.isEmpty()) {
                return Collections.emptySet();
            }
            Set<Long> active = new HashSet<>();
            for (String member : members) {
                Long userId = Long.parseLong(member);
                if (Boolean.TRUE.equals(redisTemplate.hasKey(userKey(userId)))) {
                    active.add(userId);
                } else {
                    // Clean up expired TTL entry from the index set.
                    redisTemplate.opsForSet().remove(ONLINE_SET_KEY, member);
                }
            }
            return active;
        } catch (Exception ex) {
            log.warn("Redis unavailable while listing online users: {}", ex.getMessage());
            return Collections.emptySet();
        }
    }

    private String userKey(Long userId) {
        return USER_KEY_PREFIX + userId;
    }
}
