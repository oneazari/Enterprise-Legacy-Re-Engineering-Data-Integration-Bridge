package com.eldib.exception;

/**
 * Thrown when the copybook schema definition itself is invalid.
 *
 * This is detected once at application startup when the schema is
 * loaded — not at runtime per transaction. Examples of violations:
 *   - Two fields with overlapping byte ranges
 *   - Total field lengths do not add up to the declared record length
 *   - A field declares a negative or zero length
 */
public class SchemaViolationException extends EldibException {

    public SchemaViolationException(String message) {
        super(message);
    }
}