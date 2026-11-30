package com.chatapp.dto;

/**
 * Public user representation (never exposes password hashes).
 */
public record UserResponse(
    Long id,
    String username,
    String email,
    String displayName,
    boolean online
) {}
