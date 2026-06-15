package com.eldib.exception;

/**
 * Thrown when a field value exceeds its schema-defined byte length.
 *
 * Carries full diagnostic context so the caller knows exactly which
 * field failed, what was expected, and what was received.
 * In a financial system, silent truncation of an account ID or amount
 * is a data integrity violation — this must always be explicit.
 */
public class DataTruncationException extends EldibException {

    private final String fieldName;
    private final int allowedLength;
    private final int actualLength;
    private final String offendingValue;

    public DataTruncationException(
            String fieldName,
            int allowedLength,
            int actualLength,
            String offendingValue) {

        super(String.format(
            "Field '%s' exceeds maximum length. Allowed: %d bytes, " +
            "Actual: %d bytes, Value: '%s'",
            fieldName, allowedLength, actualLength, offendingValue
        ));

        this.fieldName      = fieldName;
        this.allowedLength  = allowedLength;
        this.actualLength   = actualLength;
        this.offendingValue = offendingValue;
    }

    public String getFieldName()      { return fieldName;      }
    public int getAllowedLength()      { return allowedLength;  }
    public int getActualLength()       { return actualLength;   }
    public String getOffendingValue() { return offendingValue; }
}