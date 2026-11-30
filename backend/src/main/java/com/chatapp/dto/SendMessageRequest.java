package com.chatapp.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * WebSocket STOMP payload sent by a client to post a message.
 * Notice senderId is NOT accepted from the client; it is always derived from the JWT principal.
 */
public record SendMessageRequest(
    @NotNull(message = "Room ID is required")
    Long roomId,

    @NotBlank(message = "Message content cannot be blank")
    @Size(max = 2000, message = "Message cannot exceed 2000 characters")
    String content,

    @Size(max = 64, message = "Client message ID cannot exceed 64 characters")
    String clientMessageId
) {}
