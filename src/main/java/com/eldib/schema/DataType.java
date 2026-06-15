package com.eldib.schema;

/**
 * Represents the supported data types for fields in the copybook schema.
 *
 * This sealed interface ensures only the three known types exist in the
 * system. The transformation engine uses pattern matching on these types
 * to decide how to serialize and deserialize each field.
 *
 * ALPHA          - Plain text. Padded with spaces.
 *                  Example: "USD" in a 3-byte field → "USD"
 *
 * NUMERIC        - Unsigned integer. Zero-padded on the left.
 *                  Example: 42 in a 6-byte field → "000042"
 *
 * SIGNED_DECIMAL - Financial amount with implied decimal point.
 *                  No decimal character is stored — the position
 *                  is implied by schema convention (always 2 places).
 *                  Example: 150.55 in a 12-byte field → "000000015055"
 *                  Example: -150.55 → "-00000015055"
 */
public enum DataType {
    ALPHA,
    NUMERIC,
    SIGNED_DECIMAL
}