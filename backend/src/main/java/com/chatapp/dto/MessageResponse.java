package com.chatapp.dto;

import java.time.Instant;

/**
 * Public message DTO returned by REST history and broadcast over STOMP.
 */
public record MessageResponse(
    Long id,
    Long roomId,
    Long senderId,
    String senderUsername,
    String senderDisplayName,
    String content,
    String clientMessageId,
    Instant createdAt
) {}
