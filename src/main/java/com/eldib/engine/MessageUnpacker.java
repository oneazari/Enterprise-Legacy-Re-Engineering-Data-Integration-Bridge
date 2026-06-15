package com.eldib.engine;

import com.eldib.exception.EldibException;
import com.eldib.exception.SchemaViolationException;
import com.eldib.schema.FieldDefinition;
import com.eldib.schema.SchemaRegistry;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

/**
 * Deserializes a fixed-width mainframe flat record string back into
 * a TransactionRecord, driven entirely by the SchemaRegistry.
 *
 * This is the exact reverse of MessagePacker.
 *
 * THREAD SAFETY: Stateless. All values are local to each method call.
 * Safe to share a single instance across concurrent requests.
 *
 * DESIGN: Like MessagePacker, this class knows nothing about specific
 * field names or positions. It reads the schema and applies rules
 * generically. Adding a new field requires only a copybook.yml change.
 */
@Component
public class MessageUnpacker {

    private final SchemaRegistry schemaRegistry;

    public MessageUnpacker(SchemaRegistry schemaRegistry) {
        this.schemaRegistry = schemaRegistry;
    }

    /**
     * Unpacks a fixed-width flat string into a TransactionRecord.
     *
     * @param flatRecord the raw mainframe string of exactly totalLength bytes
     * @return a fully populated TransactionRecord with clean typed values
     * @throws EldibException if the record length is wrong or parsing fails
     */
    public TransactionRecord unpack(String flatRecord) throws EldibException {

        // Guard: reject records that aren't exactly the right length
        int expectedLength = schemaRegistry.getTotalLength();
        if (flatRecord.length() != expectedLength) {
            throw new SchemaViolationException(
                "Flat record length mismatch. Expected: " + expectedLength +
                " bytes, Actual: " + flatRecord.length() + " bytes. " +
                "Record: '" + flatRecord + "'"
            );
        }

        // Extract each field by slicing the string at schema-defined offsets
        Map<String, String> extracted = new HashMap<>();

        for (FieldDefinition fieldDef : schemaRegistry.getFields()) {

            // Slice the raw bytes for this field
            String raw = flatRecord.substring(
                fieldDef.startByte(),
                fieldDef.startByte() + fieldDef.length()
            );

            // Route to the correct parser based on data type
            String parsed = switch (fieldDef.dataType()) {
                case ALPHA          -> parseAlpha(raw);
                case NUMERIC        -> parseNumeric(raw);
                case SIGNED_DECIMAL -> parseSignedDecimal(raw);
            };

            extracted.put(fieldDef.fieldName(), parsed);
        }

        // Assemble the TransactionRecord from the extracted map
        return new TransactionRecord(
            extracted.get("accountId"),
            extracted.get("customerName"),
            extracted.get("amount"),
            extracted.get("currency")
        );
    }

    // ---------------------------------------------------------------
    // Private parsing methods — one per DataType
    // ---------------------------------------------------------------

    /**
     * Parses an ALPHA field.
     * Strips trailing space padding and returns the clean value.
     *
     * Example: "John Smith          " → "John Smith"
     * Example: "USD" (no padding)    → "USD"
     */
    private String parseAlpha(String raw) {
        // stripTrailing() removes only trailing whitespace — not leading.
        // We use this instead of trim() to preserve intentional
        // leading spaces if any field ever needs them.
        return raw.stripTrailing();
    }

    /**
     * Parses a NUMERIC field.
     * Strips leading zero padding and returns the clean integer string.
     *
     * Example: "000042" → "42"
     * Example: "000000" → "0"
     */
    private String parseNumeric(String raw) {
        // replaceAll strips leading zeros.
        // The regex "^0+" means "one or more zeros at the start".
        // The "or 0" fallback handles the all-zeros case → returns "0"
        // not an empty string.
        String stripped = raw.replaceAll("^0+", "");
        return stripped.isEmpty() ? "0" : stripped;
    }

    /**
     * Parses a SIGNED_DECIMAL field.
     * Converts an implied-decimal integer string back to a
     * standard decimal string with 2 explicit decimal places.
     *
     * Examples:
     *   "000000015055" →  "150.55"
     *   "-00000002000" → "-20.00"
     *   "000000000001" →   "0.01"
     */
    private String parseSignedDecimal(String raw) {
        boolean isNegative = raw.startsWith("-");

        // Strip the sign character if present
        String digits = isNegative ? raw.substring(1) : raw;

        // Strip leading zeros from the digit string
        String stripped = digits.replaceAll("^0+", "");
        if (stripped.isEmpty()) stripped = "0";

        // Reconstruct using BigDecimal to restore the implied decimal point.
        // The schema convention is always 2 implied decimal places.
        // So 15055 → 150.55, 1 → 0.01
        BigDecimal value = new BigDecimal(stripped)
            .divide(new BigDecimal("100"))
            .setScale(2);

        // Re-apply the negative sign if needed
        if (isNegative) {
            value = value.negate();
        }

        // Return as a plain decimal string — no scientific notation
        return value.toPlainString();
    }
}