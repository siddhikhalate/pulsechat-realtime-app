package com.chatapp.dto;

import java.time.Instant;
import java.util.Map;

/**
 * Standard JSON error payload returned by the global exception handler.
 */
public record ApiErrorResponse(
    int status,
    String error,
    String message,
    String path,
    Instant timestamp,
    Map<String, String> fieldErrors
) {
    public static ApiErrorResponse of(int status, String error, String message, String path) {
        return new ApiErrorResponse(status, error, message, path, Instant.now(), null);
    }
}
