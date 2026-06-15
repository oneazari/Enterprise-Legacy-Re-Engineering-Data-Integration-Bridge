package com.eldib.gateway;

import com.eldib.engine.MessagePacker;
import com.eldib.engine.MessageUnpacker;
import com.eldib.engine.TransactionRecord;
import com.eldib.exception.EldibException;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.stream.Collectors;

/**
 * REST controller exposing the ELDIB transformation engine via HTTP.
 *
 * Versioned under /api/v1 — the version prefix is an enterprise
 * standard that allows a v2 endpoint to coexist without breaking
 * existing callers.
 *
 * Endpoints:
 *   POST /api/v1/transactions/ingest    — pack JSON to flat record
 *   POST /api/v1/transactions/reconcile — unpack flat record to JSON
 */
@RestController
@RequestMapping("/api/v1/transactions")
public class TransactionController {

    private final MessagePacker   packer;
    private final MessageUnpacker unpacker;

    // Constructor injection — the Spring-preferred pattern.
    // Never use @Autowired on fields; constructor injection is
    // testable, explicit, and works with immutable fields.
    public TransactionController(
            MessagePacker packer,
            MessageUnpacker unpacker) {
        this.packer   = packer;
        this.unpacker = unpacker;
    }

    // ----------------------------------------------------------------
    // POST /api/v1/transactions/ingest
    // ----------------------------------------------------------------

    /**
     * Ingestion endpoint: accepts a JSON transaction, packs it into
     * a fixed-width mainframe flat record, and returns both.
     *
     * @Valid triggers Spring's validation on TransactionRequest fields.
     * If any @NotBlank, @Size, or @Pattern constraint fails,
     * Spring intercepts the request and our handleValidationErrors()
     * method below returns a 400 before this method is even called.
     */
    @PostMapping("/ingest")
    public ResponseEntity<TransactionResponse> ingest(
            @Valid @RequestBody TransactionRequest request) {

        try {
            // Map the request to the engine's internal record type
            TransactionRecord record = new TransactionRecord(
                request.accountId(),
                request.customerName(),
                request.amount(),
                request.currency()
            );

            // Pack it — this is the core transformation
            String flatRecord = packer.pack(record);

            return ResponseEntity.ok(
                TransactionResponse.success(
                    record.accountId(),
                    record.customerName(),
                    record.amount(),
                    record.currency(),
                    flatRecord
                )
            );

        } catch (EldibException e) {
            // DataTruncationException or SchemaViolationException
            // Return 422 Unprocessable Entity — the request was
            // structurally valid JSON but semantically unprocessable
            return ResponseEntity
                .status(HttpStatus.UNPROCESSABLE_ENTITY)
                .body(TransactionResponse.error(e.getMessage()));
        }
    }

    // ----------------------------------------------------------------
    // POST /api/v1/transactions/reconcile
    // ----------------------------------------------------------------

    /**
     * Reconciliation endpoint: accepts a raw flat record string,
     * unpacks it back into structured JSON.
     *
     * The request body is a plain string — the raw 43-byte flat record.
     */
    @PostMapping("/reconcile")
    public ResponseEntity<TransactionResponse> reconcile(
            @RequestBody String flatRecord) {

        try {
            TransactionRecord record = unpacker.unpack(flatRecord);

            return ResponseEntity.ok(
                TransactionResponse.success(
                    record.accountId(),
                    record.customerName(),
                    record.amount(),
                    record.currency(),
                    flatRecord
                )
            );

        } catch (EldibException e) {
            return ResponseEntity
                .status(HttpStatus.UNPROCESSABLE_ENTITY)
                .body(TransactionResponse.error(e.getMessage()));
        }
    }

    // ----------------------------------------------------------------
    // Validation error handler
    // ----------------------------------------------------------------

    /**
     * Intercepts Spring's validation failures and formats them cleanly.
     *
     * Without this, Spring returns a verbose internal error object.
     * With this, callers get a clean list of exactly which fields
     * failed and why — which is what a production API should return.
     *
     * Returns HTTP 400 Bad Request with a readable error message.
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<TransactionResponse> handleValidationErrors(
            MethodArgumentNotValidException ex) {

        List<String> errors = ex.getBindingResult()
            .getFieldErrors()
            .stream()
            .map(FieldError::getDefaultMessage)
            .collect(Collectors.toList());

        String message = "Validation failed: " + String.join(", ", errors);

        return ResponseEntity
            .status(HttpStatus.BAD_REQUEST)
            .body(TransactionResponse.error(message));
    }
}