package com.pipemend.pipeline.metrics;

import java.time.OffsetDateTime;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.simple.JdbcClient;

/** Rows that satisfy every CHECK of docs/05, written by hand so each test knows its expected metrics. */
final class MetricsSeed {

    private final JdbcClient jdbc;

    MetricsSeed(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    UUID batch(String status, OffsetDateTime receivedAt, int read) {
        UUID id = UUID.randomUUID();
        jdbc.sql("""
                        INSERT INTO ingestion_batch (id, source_filename, source_type, source_checksum,
                            source_size_bytes, schema_name, schema_version, status, failure_reason, read_count,
                            received_at)
                        VALUES (:id, 'seed.csv', 'CSV', :checksum, 1, 'sales_transaction', '1', :status,
                            :failure, :read, :received)
                        """)
                .param("id", id)
                .param("checksum", id.toString().replace("-", "").repeat(2))
                .param("status", status)
                .param(
                        "failure",
                        switch (status) {
                            case "FAILED" -> "INFRASTRUCTURE_ERROR";
                            case "REJECTED" -> "INVALID_FILE_FORMAT";
                            default -> null;
                        })
                .param("read", read)
                .param("received", receivedAt)
                .update();
        return id;
    }

    void loaded(UUID batchId, int row, String origin) {
        jdbc.sql("""
                        INSERT INTO sales_transaction (batch_id, source_row_number, invoice_no, is_cancellation,
                            stock_code, quantity, invoice_date, unit_price, line_total, country, load_origin)
                        VALUES (:batch, :row, '536365', false, '85123A', 1, TIMESTAMP '2010-12-01 08:26:00', 2.55,
                            2.55, 'United Kingdom', :origin)
                        """)
                .param("batch", batchId)
                .param("row", row)
                .param("origin", origin)
                .update();
    }

    void quarantined(UUID batchId, int row, String reason, @Nullable String maxSeverity) {
        jdbc.sql("""
                        INSERT INTO quarantine_record (batch_id, source_row_number, raw_payload, violations, summary,
                            max_severity, quarantine_reason)
                        VALUES (:batch, :row, '{}', '[]', 'seeded', :severity, :reason)
                        """)
                .param("batch", batchId)
                .param("row", row)
                .param("severity", maxSeverity)
                .param("reason", reason)
                .update();
    }

    /** The row must be loaded AUTO_CORRECTED first (fk_correction_sales). */
    void corrected(UUID batchId, int row, String field, String operation) {
        jdbc.sql("""
                        INSERT INTO correction_log (batch_id, source_row_number, field_name, error_code, operation,
                            original_value, corrected_value, confidence, severity, ai_explanation, ai_provider,
                            ai_model, prompt_version, ai_request_id)
                        VALUES (:batch, :row, :field, 'INVALID_FORMAT', :operation, ' x', 'x', 0.950, 'LOW',
                            'seeded', 'mock', 'mock-rules-v1', 'triage_v1', :request)
                        """)
                .param("batch", batchId)
                .param("row", row)
                .param("field", field)
                .param("operation", operation)
                .param("request", UUID.randomUUID())
                .update();
    }

    void aiCall(
            UUID batchId,
            String outcome,
            @Nullable Integer latencyMs,
            @Nullable Integer inputTokens,
            @Nullable Integer outputTokens,
            @Nullable Integer llmCalls) {
        jdbc.sql("""
                        INSERT INTO ai_call_log (request_id, batch_id, endpoint, outcome, latency_ms, input_tokens,
                            output_tokens, llm_calls)
                        VALUES (:request, :batch, 'TRIAGE', :outcome, :latency, :input, :output, :llm)
                        """)
                .param("request", UUID.randomUUID())
                .param("batch", batchId)
                .param("outcome", outcome)
                .param("latency", latencyMs)
                .param("input", inputTokens)
                .param("output", outputTokens)
                .param("llm", llmCalls)
                .update();
    }
}
