package com.chatapp.dto;

/**
 * Returned after successful login or registration.
 */
public record AuthResponse(
    String accessToken,
    String tokenType,
    long expiresInMs,
    UserResponse user
) {}
