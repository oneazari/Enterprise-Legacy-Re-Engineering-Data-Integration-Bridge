package com.eldib.exception;

/**
 * Base exception for all ELDIB system errors.
 *
 * All domain-specific exceptions extend this class, allowing callers
 * to catch either a specific error or any ELDIB error with one handler.
 *
 * This is a CHECKED exception — callers must explicitly handle or
 * declare it. This is intentional: data transformation failures in a
 * financial system must never be silently swallowed.
 */
public class EldibException extends Exception {

    public EldibException(String message) {
        super(message);
    }

    public EldibException(String message, Throwable cause) {
        super(message, cause);
    }
}