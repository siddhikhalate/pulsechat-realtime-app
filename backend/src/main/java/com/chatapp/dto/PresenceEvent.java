package com.chatapp.dto;

/**
 * STOMP broadcast notifying connected clients when a user comes online or goes offline.
 */
public record PresenceEvent(
    Long userId,
    String username,
    boolean online
) {}
