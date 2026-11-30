package com.chatapp.service;

import java.util.Set;

/**
 * Tracks real-time online/offline user presence with automatic TTL expiration.
 */
public interface PresenceService {

    void markOnline(Long userId);

    void markOffline(Long userId);

    boolean isOnline(Long userId);

    Set<Long> getOnlineUserIds();
}
