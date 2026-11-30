package com.chatapp.service;

import java.time.Instant;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

/**
 * In-memory TTL presence fallback used when Redis is disabled (e.g., automated test profile).
 */
@Service
@ConditionalOnProperty(name = "app.presence.redis-enabled", havingValue = "false")
public class InMemoryPresenceService implements PresenceService {

    private final Map<Long, Instant> activeUntil = new ConcurrentHashMap<>();
    private final long ttlSeconds;

    public InMemoryPresenceService(@Value("${app.presence.ttl-seconds:60}") long ttlSeconds) {
        this.ttlSeconds = ttlSeconds;
    }

    @Override
    public void markOnline(Long userId) {
        activeUntil.put(userId, Instant.now().plusSeconds(ttlSeconds));
    }

    @Override
    public void markOffline(Long userId) {
        activeUntil.remove(userId);
    }

    @Override
    public boolean isOnline(Long userId) {
        Instant expiry = activeUntil.get(userId);
        if (expiry == null || Instant.now().isAfter(expiry)) {
            activeUntil.remove(userId);
            return false;
        }
        return true;
    }

    @Override
    public Set<Long> getOnlineUserIds() {
        Instant now = Instant.now();
        return activeUntil.entrySet().stream()
            .filter(e -> !now.isAfter(e.getValue()))
            .map(Map.Entry::getKey)
            .collect(Collectors.toSet());
    }
}
