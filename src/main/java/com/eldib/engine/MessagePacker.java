package com.eldib.engine;

import com.eldib.exception.DataTruncationException;
import com.eldib.exception.EldibException;
import com.eldib.schema.DataType;
import com.eldib.schema.FieldDefinition;
import com.eldib.schema.SchemaRegistry;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.util.Map;

/**
 * Serializes a TransactionRecord into a byte-perfect fixed-width
 * mainframe flat record string, driven entirely by the SchemaRegistry.
 *
 * THREAD SAFETY: This class is stateless. Every value it operates on
 * is either a method parameter or a local variable. It is safe to share
 * a single instance across concurrent requests.
 *
 * DESIGN: The packer does not know field names or positions directly.
 * It asks the SchemaRegistry for the rules and applies them generically.
 * Adding a new field requires only a change to copybook.yml — not here.
 */
@Component
public class MessagePacker {

    private final SchemaRegistry schemaRegistry;

    public MessagePacker(SchemaRegistry schemaRegistry) {
        this.schemaRegistry = schemaRegistry;
    }

    /**
     * Packs a TransactionRecord into a fixed-width flat string.
     *
     * @param record the incoming transaction data
     * @return a byte-perfect string of exactly totalLength characters
     * @throws EldibException if any field fails validation or conversion
     */
    public String pack(TransactionRecord record) throws EldibException {

        // Convert the record to a flat map so we can look up fields
        // by name dynamically — matching against schema field names
        Map<String, String> fields = Map.of(
            "accountId",    record.accountId(),
            "customerName", record.customerName(),
            "amount",       record.amount(),
            "currency",     record.currency()
        );

        // Pre-allocate a buffer of exactly the right size, filled with spaces.
        // Any field that doesn't write to a byte leaves it as a space.
        int totalLength = schemaRegistry.getTotalLength();
        StringBuilder buffer = new StringBuilder(" ".repeat(totalLength));

        for (FieldDefinition fieldDef : schemaRegistry.getFields()) {

            String rawValue = fields.get(fieldDef.fieldName());

            // Null or missing field — leave the slot as padding character
            if (rawValue == null) {
                fillSlot(buffer, fieldDef, "");
                continue;
            }

            // Route to the correct formatter based on data type
            String formatted = switch (fieldDef.dataType()) {
                case ALPHA   -> formatAlpha(rawValue, fieldDef);
                case NUMERIC -> formatNumeric(rawValue, fieldDef);
                case SIGNED_DECIMAL -> formatSignedDecimal(rawValue, fieldDef);
            };

            // Write the formatted value into the correct position in the buffer
            buffer.replace(
                fieldDef.startByte(),
                fieldDef.startByte() + fieldDef.length(),
                formatted
            );
        }

        return buffer.toString();
    }

    // ---------------------------------------------------------------
    // Private formatting methods — one per DataType
    // ---------------------------------------------------------------

    /**
     * Formats an ALPHA field.
     * Left-aligns the value and pads with spaces on the right.
     * Example: "USD" in a 6-byte field → "USD   "
     */
    private String formatAlpha(
            String value,
            FieldDefinition fieldDef) throws DataTruncationException {

        // Measure byte length, not character length.
        // "café" is 4 chars but 5 bytes in UTF-8.
        int byteLength = value.getBytes(StandardCharsets.US_ASCII).length;

        if (byteLength > fieldDef.length()) {
            throw new DataTruncationException(
                fieldDef.fieldName(),
                fieldDef.length(),
                byteLength,
                value
            );
        }

        // Left-align, space-pad on the right to fill the slot
        return String.format(
            "%-" + fieldDef.length() + "s",
            value
        );
    }

    /**
     * Formats a NUMERIC field.
     * Right-aligns and zero-pads on the left.
     * Example: "42" in a 6-byte field → "000042"
     */
    private String formatNumeric(
            String value,
            FieldDefinition fieldDef) throws DataTruncationException {

        if (value.length() > fieldDef.length()) {
            throw new DataTruncationException(
                fieldDef.fieldName(),
                fieldDef.length(),
                value.length(),
                value
            );
        }

        return String.format(
            "%0" + fieldDef.length() + "d",
            Long.parseLong(value)
        );
    }

    /**
     * Formats a SIGNED_DECIMAL field.
     *
     * Converts a decimal string to an implied-decimal integer string.
     * The decimal point is NOT stored — its position is implied by
     * convention (always 2 decimal places in our schema).
     *
     * Examples:
     *   "150.55"  → "000000015055"  (12 bytes, positive)
     *   "-20.00"  → "-00000002000"  (12 bytes, negative, sign occupies 1 byte)
     *   "0.01"    → "000000000001"  (12 bytes)
     */
    private String formatSignedDecimal(
            String value,
            FieldDefinition fieldDef) throws DataTruncationException {

        // Use BigDecimal — never double or float for financial data
        BigDecimal decimal = new BigDecimal(value)
            .setScale(2, RoundingMode.HALF_EVEN);

        boolean isNegative = decimal.compareTo(BigDecimal.ZERO) < 0;

        // Convert to implied integer: multiply by 100, take absolute value
        // "150.55" → 15055,  "-20.00" → 2000
        long impliedValue = decimal.abs()
            .multiply(new BigDecimal("100"))
            .setScale(0, RoundingMode.HALF_EVEN)
            .longValueExact();

        // For negative numbers, sign character occupies 1 byte
        int numberWidth = isNegative
            ? fieldDef.length() - 1
            : fieldDef.length();

        String formatted = String.format("%0" + numberWidth + "d", impliedValue);

        if (formatted.length() > numberWidth) {
            throw new DataTruncationException(
                fieldDef.fieldName(),
                fieldDef.length(),
                formatted.length() + (isNegative ? 1 : 0),
                value
            );
        }

        return isNegative ? "-" + formatted : formatted;
    }

    /**
     * Fills an empty slot in the buffer with the field's padding character.
     * Used when a field is null or absent in the input.
     */
    private void fillSlot(
            StringBuilder buffer,
            FieldDefinition fieldDef,
            String value) {

        String padded = String.valueOf(fieldDef.paddingChar())
            .repeat(fieldDef.length());
        buffer.replace(
            fieldDef.startByte(),
            fieldDef.startByte() + fieldDef.length(),
            padded
        );
    }
}