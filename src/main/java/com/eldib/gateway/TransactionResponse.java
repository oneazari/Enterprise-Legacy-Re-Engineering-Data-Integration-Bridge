package com.eldib.gateway;

/**
 * Represents the outbound JSON response for a single transaction.
 *
 * The response carries both the original structured data AND the
 * raw flat record — this lets the caller see exactly what was
 * written to the mainframe, which is critical for audit purposes.
 *
 * status values:
 *   "SUCCESS" — transaction was packed successfully
 *   "ERROR"   — transformation failed (see message field)
 */
public record TransactionResponse(
        String status,
        String message,
        String accountId,
        String customerName,
        String amount,
        String currency,
        String flatRecord
) {
    /**
     * Factory method for a successful pack response.
     * Named factory methods are cleaner than telescoping constructors.
     */
    public static TransactionResponse success(
            String accountId,
            String customerName,
            String amount,
            String currency,
            String flatRecord) {

        return new TransactionResponse(
            "SUCCESS",
            "Transaction packed successfully",
            accountId,
            customerName,
            amount,
            currency,
            flatRecord
        );
    }

    /**
     * Factory method for an error response.
     * flatRecord is null when packing failed.
     */
    public static TransactionResponse error(String message) {
        return new TransactionResponse(
            "ERROR",
            message,
            null, null, null, null, null
        );
    }
}