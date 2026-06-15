package com.eldib.engine;

/**
 * Immutable data transport object representing one financial transaction.
 *
 * This is a Java Record — the cleanest way to model pure data in Java 21.
 * It carries exactly the four fields our copybook schema defines.
 *
 * The amount is stored as a String here intentionally — we never want
 * a double or float touching financial data. BigDecimal conversion
 * happens inside the transformation engine only.
 *
 * @param accountId    8-character alphanumeric account identifier
 * @param customerName Customer's full name, max 20 characters
 * @param amount       Decimal string e.g. "150.55" or "-20.00"
 * @param currency     3-letter ISO currency code e.g. "USD"
 */
public record TransactionRecord(
        String accountId,
        String customerName,
        String amount,
        String currency
) {}