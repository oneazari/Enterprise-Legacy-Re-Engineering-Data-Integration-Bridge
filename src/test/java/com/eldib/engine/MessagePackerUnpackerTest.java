package com.eldib.engine;

import com.eldib.exception.DataTruncationException;
import com.eldib.exception.EldibException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Random;

import static org.assertj.core.api.Assertions.*;

/**
 * Comprehensive test suite for the transformation engine.
 *
 * Tests are organized into four categories:
 *   1. Basic field formatting (pack direction)
 *   2. Basic field parsing   (unpack direction)
 *   3. Round-trip integrity  (pack → unpack → compare)
 *   4. Edge cases and exception handling
 */
@SpringBootTest
class MessagePackerUnpackerTest {

    @Autowired
    private MessagePacker   packer;

    @Autowired
    private MessageUnpacker unpacker;

    // ================================================================
    // Category 1: Packing (Serialization) Tests
    // ================================================================

    @Test
    @DisplayName("Pack: account ID is left-aligned in first 8 bytes")
    void shouldPackAccountIdInCorrectPosition() throws EldibException {
        TransactionRecord record = new TransactionRecord(
            "ACC00001", "John Smith", "150.55", "USD"
        );

        String flat = packer.pack(record);

        // accountId occupies bytes 0-7
        assertThat(flat.substring(0, 8))
            .isEqualTo("ACC00001");
    }

    @Test
    @DisplayName("Pack: short customer name is space-padded to 20 bytes")
    void shouldPadCustomerNameWithSpaces() throws EldibException {
        TransactionRecord record = new TransactionRecord(
            "ACC00001", "John Smith", "150.55", "USD"
        );

        String flat = packer.pack(record);

        // customerName occupies bytes 8-27 (20 bytes)
        assertThat(flat.substring(8, 28))
            .isEqualTo("John Smith          "); // 10 trailing spaces
    }

    @Test
    @DisplayName("Pack: amount 150.55 converts to implied decimal 000000015055")
    void shouldConvertAmountToImpliedDecimal() throws EldibException {
        TransactionRecord record = new TransactionRecord(
            "ACC00001", "John Smith", "150.55", "USD"
        );

        String flat = packer.pack(record);

        // amount occupies bytes 28-39 (12 bytes)
        assertThat(flat.substring(28, 40))
            .isEqualTo("000000015055");
    }

    @Test
    @DisplayName("Pack: negative amount includes leading minus sign")
    void shouldPackNegativeAmountWithSign() throws EldibException {
        TransactionRecord record = new TransactionRecord(
            "ACC00001", "John Smith", "-20.00", "USD"
        );

        String flat = packer.pack(record);

        assertThat(flat.substring(28, 40))
            .isEqualTo("-00000002000");
    }

    @Test
    @DisplayName("Pack: total record length is exactly 43 bytes")
    void shouldProduceExactRecordLength() throws EldibException {
        TransactionRecord record = new TransactionRecord(
            "ACC00001", "John Smith", "150.55", "USD"
        );

        String flat = packer.pack(record);

        assertThat(flat).hasSize(43);
    }

    @Test
    @DisplayName("Pack: currency is placed in the last 3 bytes")
    void shouldPackCurrencyInCorrectPosition() throws EldibException {
        TransactionRecord record = new TransactionRecord(
            "ACC00001", "John Smith", "150.55", "USD"
        );

        String flat = packer.pack(record);

        // currency occupies bytes 40-42 (3 bytes)
        assertThat(flat.substring(40, 43))
            .isEqualTo("USD");
    }

    // ================================================================
    // Category 2: Unpacking (Deserialization) Tests
    // ================================================================

    @Test
    @DisplayName("Unpack: extracts account ID correctly")
    void shouldUnpackAccountId() throws EldibException {
        // Manually constructed flat record — spaces used for padding
        String flat = "ACC00001John Smith          000000015055USD";

        TransactionRecord record = unpacker.unpack(flat);

        assertThat(record.accountId()).isEqualTo("ACC00001");
    }

    @Test
    @DisplayName("Unpack: strips trailing spaces from customer name")
    void shouldStripPaddingFromCustomerName() throws EldibException {
        String flat = "ACC00001John Smith          000000015055USD";

        TransactionRecord record = unpacker.unpack(flat);

        assertThat(record.customerName()).isEqualTo("John Smith");
    }

    @Test
    @DisplayName("Unpack: restores implied decimal in amount")
    void shouldRestoreImpliedDecimal() throws EldibException {
        String flat = "ACC00001John Smith          000000015055USD";

        TransactionRecord record = unpacker.unpack(flat);

        assertThat(record.amount()).isEqualTo("150.55");
    }

    @Test
    @DisplayName("Unpack: restores negative amount correctly")
    void shouldRestoreNegativeAmount() throws EldibException {
        String flat = "ACC00001John Smith          -00000002000USD";

        TransactionRecord record = unpacker.unpack(flat);

        assertThat(record.amount()).isEqualTo("-20.00");
    }

    // ================================================================
    // Category 3: Round-Trip Integrity Tests
    // ================================================================

    @Test
    @DisplayName("Round-trip: pack then unpack returns identical record")
    void shouldRoundTripCorrectly() throws EldibException {
        TransactionRecord original = new TransactionRecord(
            "ACC00001", "John Smith", "150.55", "USD"
        );

        String flat           = packer.pack(original);
        TransactionRecord result = unpacker.unpack(flat);

        assertThat(result.accountId())    .isEqualTo(original.accountId());
        assertThat(result.customerName()) .isEqualTo(original.customerName());
        assertThat(result.amount())       .isEqualTo(original.amount());
        assertThat(result.currency())     .isEqualTo(original.currency());
    }

    @ParameterizedTest
    @DisplayName("Round-trip: various amounts survive pack/unpack without loss")
    @CsvSource({
        "0.01",
        "0.10",
        "1.00",
        "99.99",
        "1000.00",
        "9999999.99",
        "-0.01",
        "-99.99",
        "-1000.00"
    })
    void shouldRoundTripAmountsWithoutLoss(String amount) throws EldibException {
        TransactionRecord original = new TransactionRecord(
            "ACC00001", "Test User", amount, "USD"
        );

        String flat              = packer.pack(original);
        TransactionRecord result = unpacker.unpack(flat);

        // Compare as BigDecimal to normalise scale differences
        BigDecimal expected = new BigDecimal(amount)
            .setScale(2, RoundingMode.HALF_EVEN);
        BigDecimal actual = new BigDecimal(result.amount())
            .setScale(2, RoundingMode.HALF_EVEN);

        assertThat(actual).isEqualByComparingTo(expected);
    }

    @Test
    @DisplayName("Round-trip: 10,000 random amounts — zero penny loss")
    void shouldMaintainPrecisionAcross10000RandomTransactions()
            throws EldibException {

        Random random  = new Random(42); // fixed seed = reproducible
        int failures   = 0;
        StringBuilder failureLog = new StringBuilder();

        for (int i = 0; i < 10_000; i++) {

            // Generate a random amount between -99999.99 and +99999.99
            // with exactly 2 decimal places
            long cents  = (long)(random.nextDouble() * 9_999_999) - 4_999_999;
            BigDecimal amount = new BigDecimal(cents)
                .divide(new BigDecimal("100"))
                .setScale(2, RoundingMode.HALF_EVEN);

            TransactionRecord original = new TransactionRecord(
                "ACC" + String.format("%05d", i),
                "Test User",
                amount.toPlainString(),
                "USD"
            );

            try {
                String flat = packer.pack(original);
                TransactionRecord result = unpacker.unpack(flat);

                BigDecimal recovered = new BigDecimal(result.amount())
                    .setScale(2, RoundingMode.HALF_EVEN);

                if (amount.compareTo(recovered) != 0) {
                    failures++;
                    failureLog.append(String.format(
                        "  Iteration %d: expected %s, got %s%n",
                        i, amount.toPlainString(), result.amount()
                    ));
                }
            } catch (EldibException e) {
                failures++;
                failureLog.append(String.format(
                    "  Iteration %d: exception for amount %s: %s%n",
                    i, amount.toPlainString(), e.getMessage()
                ));
            }
        }

        // One assertion with full failure context if anything went wrong
        assertThat(failures)
            .withFailMessage(
                "%d of 10,000 transactions failed precision check:%n%s",
                failures, failureLog
            )
            .isZero();
    }

    // ================================================================
    // Category 4: Edge Cases and Exception Handling
    // ================================================================

    @Test
    @DisplayName("Exception: customer name exceeding 20 bytes throws " +
                 "DataTruncationException with correct context")
    void shouldThrowDataTruncationForLongCustomerName() {
        TransactionRecord record = new TransactionRecord(
            "ACC00001",
            "Alexander the Great III",  // 23 characters — too long
            "150.55",
            "USD"
        );

        // assertThatThrownBy: asserts the code throws AND lets us
        // inspect the exception that was thrown
        assertThatThrownBy(() -> packer.pack(record))
            .isInstanceOf(DataTruncationException.class)
            .satisfies(ex -> {
                DataTruncationException dte = (DataTruncationException) ex;
                assertThat(dte.getFieldName())     .isEqualTo("customerName");
                assertThat(dte.getAllowedLength())  .isEqualTo(20);
                assertThat(dte.getActualLength())   .isEqualTo(23);
                assertThat(dte.getOffendingValue()) .isEqualTo("Alexander the Great III");
            });
    }

    @Test
    @DisplayName("Exception: flat record of wrong length throws " +
                 "SchemaViolationException")
    void shouldThrowSchemaViolationForWrongRecordLength() {
        String tooShort = "ACC00001John Smith";

        assertThatThrownBy(() -> unpacker.unpack(tooShort))
            .isInstanceOf(com.eldib.exception.SchemaViolationException.class);
    }

    @Test
    @DisplayName("Edge case: minimum valid amount 0.01 round-trips correctly")
    void shouldHandleMinimumAmount() throws EldibException {
        TransactionRecord record = new TransactionRecord(
            "ACC00001", "John Smith", "0.01", "USD"
        );

        String flat              = packer.pack(record);
        TransactionRecord result = unpacker.unpack(flat);

        assertThat(result.amount()).isEqualTo("0.01");
    }

    @Test
    @DisplayName("Edge case: full 20-character customer name fits exactly")
    void shouldAcceptExactLengthCustomerName() throws EldibException {
        TransactionRecord record = new TransactionRecord(
            "ACC00001",
            "ABCDEFGHIJKLMNOPQRST",  // exactly 20 characters
            "150.55",
            "USD"
        );

        String flat              = packer.pack(record);
        TransactionRecord result = unpacker.unpack(flat);

        assertThat(result.customerName()).isEqualTo("ABCDEFGHIJKLMNOPQRST");
    }
}