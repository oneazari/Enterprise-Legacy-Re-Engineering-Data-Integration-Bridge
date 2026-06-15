package com.eldib.gateway;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Represents the inbound JSON payload for a single transaction.
 *
 * Validation annotations enforce structural correctness before
 * the payload ever reaches the transformation engine.
 * If validation fails, Spring returns a 400 Bad Request automatically
 * — the engine never sees malformed data.
 *
 * This is a Java Record — immutable by design. Once Spring deserializes
 * the JSON into this record, nothing can modify it.
 */
public record TransactionRequest(

        @NotBlank(message = "accountId is required")
        @Size(max = 8, message = "accountId must not exceed 8 characters")
        @Pattern(
            regexp = "^[A-Z0-9]+$",
            message = "accountId must contain only uppercase letters and digits"
        )
        String accountId,

        @NotBlank(message = "customerName is required")
        @Size(max = 20, message = "customerName must not exceed 20 characters")
        String customerName,

        @NotBlank(message = "amount is required")
        @Pattern(
            regexp = "^-?\\d+\\.\\d{2}$",
            message = "amount must be a decimal with exactly 2 decimal places " +
                      "e.g. 150.55 or -20.00"
        )
        String amount,

        @NotBlank(message = "currency is required")
        @Size(min = 3, max = 3, message = "currency must be exactly 3 characters")
        @Pattern(
            regexp = "^[A-Z]{3}$",
            message = "currency must be 3 uppercase letters e.g. USD"
        )
        String currency
) {}