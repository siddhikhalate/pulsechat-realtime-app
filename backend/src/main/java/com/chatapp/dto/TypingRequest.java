package com.chatapp.dto;

import jakarta.validation.constraints.NotNull;

/**
 * STOMP payload sent when a user starts or stops typing in a room.
 */
public record TypingRequest(
    @NotNull(message = "Room ID is required")
    Long roomId,
    boolean typing
) {}
