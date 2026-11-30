package com.chatapp.exception;

/**
 * Thrown when a requested domain record does not exist (maps to HTTP 404).
 */
public class ResourceNotFoundException extends RuntimeException {
    public ResourceNotFoundException(String message) {
        super(message);
    }
}
