package com.chesssense.backend.exception;

/** The request conflicts with the current state, e.g. a duplicate or a resource in use (HTTP 409). */
public class ConflictException extends RuntimeException {
    public ConflictException(String message) {
        super(message);
    }
}
