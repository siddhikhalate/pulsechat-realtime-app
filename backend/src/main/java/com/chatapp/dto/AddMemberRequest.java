package com.chatapp.dto;

import jakarta.validation.constraints.NotNull;

/**
 * Request to add a user to an existing group room.
 */
public record AddMemberRequest(
    @NotNull(message = "User ID is required")
    Long userId
) {}
