package com.eldib.schema;

import com.eldib.exception.SchemaViolationException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import org.springframework.stereotype.Component;

import jakarta.annotation.PostConstruct;
import java.io.InputStream;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Loads, validates, and serves the copybook schema at application startup.
 *
 * Annotated with @Component so Spring manages it as a singleton bean.
 * The @PostConstruct method runs once after Spring creates this object,
 * loading and validating the schema before any request is processed.
 *
 * If the schema is invalid, the application refuses to start entirely.
 * This is intentional — a broken schema means nothing can work correctly.
 */
@Component
public class SchemaRegistry {

    private List<FieldDefinition> fields;
    private int totalLength;

    @PostConstruct
    @SuppressWarnings("unchecked") // Jackson YAML deserializes to raw Map;
                                   // structure is validated immediately after
    public void load() throws SchemaViolationException {
        try {
            ObjectMapper mapper = new ObjectMapper(new YAMLFactory());

            InputStream in = getClass()
                .getClassLoader()
                .getResourceAsStream("copybook.yml");

            if (in == null) {
                throw new SchemaViolationException(
                    "copybook.yml not found on classpath"
                );
            }

            // TypeReference tells Jackson the full generic type
            Map<String, Object> root = mapper.readValue(
                in,
                new TypeReference<Map<String, Object>>() {}
            );

            Map<String, Object> record =
                (Map<String, Object>) root.get("record");
            this.totalLength = (Integer) record.get("totalLength");

            List<Map<String, Object>> rawFields =
                (List<Map<String, Object>>) root.get("fields");

            this.fields = rawFields.stream()
                .map(f -> new FieldDefinition(
                    (String)  f.get("fieldName"),
                    (Integer) f.get("startByte"),
                    (Integer) f.get("length"),
                    DataType.valueOf((String) f.get("dataType")),
                    ((String) f.get("paddingChar")).charAt(0),
                    (String)  f.get("alignment")
                ))
                .toList();

            validate();

        } catch (SchemaViolationException e) {
            throw e;
        } catch (Exception e) {
            throw new SchemaViolationException(
                "Failed to load copybook schema: " + e.getMessage()
            );
        }
    }

    /**
     * Validates the loaded schema for internal consistency.
     * Checks:
     *   1. No field has zero or negative length
     *   2. No two fields have overlapping byte ranges
     *   3. Total field lengths sum to the declared record length
     */
    private void validate() throws SchemaViolationException {

        // Check 1: no zero or negative lengths
        for (FieldDefinition f : fields) {
            if (f.length() <= 0) {
                throw new SchemaViolationException(
                    "Field '" + f.fieldName() + "' has invalid length: "
                    + f.length()
                );
            }
        }

        // Check 2: no overlapping byte ranges
        for (int i = 0; i < fields.size(); i++) {
            for (int j = i + 1; j < fields.size(); j++) {
                FieldDefinition a = fields.get(i);
                FieldDefinition b = fields.get(j);
                int aEnd = a.startByte() + a.length();
                int bEnd = b.startByte() + b.length();
                if (a.startByte() < bEnd && b.startByte() < aEnd) {
                    throw new SchemaViolationException(
                        "Fields '" + a.fieldName() + "' and '" +
                        b.fieldName() + "' have overlapping byte ranges"
                    );
                }
            }
        }

        // Check 3: total length matches declaration
        int summedLength = fields.stream()
            .mapToInt(FieldDefinition::length)
            .sum();

        if (summedLength != totalLength) {
            throw new SchemaViolationException(
                "Schema total length mismatch. Declared: " + totalLength +
                " bytes, Sum of fields: " + summedLength + " bytes"
            );
        }
    }

    /**
     * Returns an unmodifiable view of the field definitions.
     * Callers cannot mutate the schema after startup.
     */
    public List<FieldDefinition> getFields() {
        return Collections.unmodifiableList(fields);
    }

    public int getTotalLength() {
        return totalLength;
    }
}