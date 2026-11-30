package com.chatapp.exception;

/**
 * Thrown when attempting to create a duplicate unique resource (maps to HTTP 409).
 */
public class DuplicateResourceException extends RuntimeException {
    public DuplicateResourceException(String message) {
        super(message);
    }
}
