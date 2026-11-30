package com.chatapp.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * Payload for logging in with username (or email) and password.
 */
public record LoginRequest(
    @NotBlank(message = "Username or email is required")
    String usernameOrEmail,

    @NotBlank(message = "Password is required")
    String password
) {}
