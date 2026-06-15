package com.eldib.schema;

/**
 * Immutable definition of a single field in the copybook schema.
 *
 * This is a Java Record — introduced in Java 16. Records are:
 *   - Immutable by default (no setters)
 *   - Automatically given equals(), hashCode(), toString()
 *   - Ideal for pure data carriers like schema definitions
 *
 * One FieldDefinition instance is created per field at startup
 * and shared safely across all concurrent requests because it
 * is completely immutable.
 *
 * @param fieldName    Matches the JSON key exactly (case-sensitive)
 * @param startByte    0-indexed position in the flat record
 * @param length       Exact byte length allocated in the flat record
 * @param dataType     Drives padding and decimal conversion logic
 * @param paddingChar  Character used to fill unused bytes
 * @param alignment    LEFT for text fields, RIGHT for numeric fields
 */
public record FieldDefinition(
        String   fieldName,
        int      startByte,
        int      length,
        DataType dataType,
        char     paddingChar,
        String   alignment
) {}