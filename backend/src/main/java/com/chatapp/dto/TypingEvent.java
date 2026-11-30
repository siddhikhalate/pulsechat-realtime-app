package com.chatapp.dto;

/**
 * STOMP broadcast sent to room subscribers when a member types.
 */
public record TypingEvent(
    Long roomId,
    Long userId,
    String username,
    String displayName,
    boolean typing
) {}
