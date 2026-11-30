package com.chatapp.exception;

/**
 * Thrown for invalid business input (maps to HTTP 400).
 */
public class BadRequestException extends RuntimeException {
    public BadRequestException(String message) {
        super(message);
    }
}
