package com.chatapp.dto;

import jakarta.validation.constraints.NotNull;

/**
 * Request to open or create a 1-to-1 chat room with another user.
 */
public record CreateDirectRoomRequest(
    @NotNull(message = "Target user ID is required")
    Long targetUserId
) {}
