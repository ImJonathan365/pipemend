package com.pipemend.pipeline.metrics;

import static org.assertj.core.api.Assertions.assertThat;

import com.pipemend.pipeline.PostgresTestConfiguration;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.UUID;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.client.RestClient;

/**
 * AC-15.5: under 1 s with 100 000 records in the base, for the global scope (the most expensive), a window and one
 * batch. The rows are seeded with generate_series and removed afterwards, so the rest of the suite never sees them.
 * The threshold is never raised: a failure here would call for an index, that is a migration (D270).
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(PostgresTestConfiguration.class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class MetricsPerformanceTest {

    private static final OffsetDateTime RECEIVED = OffsetDateTime.of(1999, 6, 1, 12, 0, 0, 0, ZoneOffset.UTC);
    private static final Duration LIMIT = Duration.ofSeconds(1);

    @LocalServerPort
    int port;

    @Autowired
    JdbcClient jdbc;

    private UUID batchId;
    private RestClient http;

    @BeforeAll
    void seed() {
        http = RestClient.create("http://localhost:" + port);
        batchId = new MetricsSeed(jdbc).batch("COMPLETED", RECEIVED, 100_000);
        // 95 000 DIRECT, 3 000 AUTO_CORRECTED with one correction each, 2 000 quarantined, and 5 000 AI calls.
        jdbc.sql("""
                        INSERT INTO sales_transaction (batch_id, source_row_number, invoice_no, is_cancellation,
                            stock_code, quantity, invoice_date, unit_price, line_total, country, load_origin)
                        SELECT :batch, g, '536365', false, '85123A', 1, TIMESTAMP '2010-12-01 08:26:00', 2.55, 2.55,
                            'United Kingdom', CASE WHEN g <= 95000 THEN 'DIRECT' ELSE 'AUTO_CORRECTED' END
                        FROM generate_series(1, 98000) g
                        """).param("batch", batchId).update();
        jdbc.sql("""
                        INSERT INTO correction_log (batch_id, source_row_number, field_name, error_code, operation,
                            original_value, corrected_value, confidence, severity, ai_explanation, ai_provider,
                            ai_model, prompt_version, ai_request_id)
                        SELECT :batch, g, 'country', 'INVALID_ENUM_VALUE', 'MAP_TO_ENUM', 'UK', 'United Kingdom',
                            0.950, 'LOW', 'seeded', 'mock', 'mock-rules-v1', 'triage_v1', gen_random_uuid()
                        FROM generate_series(95001, 98000) g
                        """).param("batch", batchId).update();
        jdbc.sql("""
                        INSERT INTO quarantine_record (batch_id, source_row_number, raw_payload, violations, summary,
                            max_severity, quarantine_reason)
                        SELECT :batch, g, '{}', '[]', 'seeded', 'HIGH', 'AI_REVIEW_REQUIRED'
                        FROM generate_series(98001, 100000) g
                        """).param("batch", batchId).update();
        jdbc.sql("""
                        INSERT INTO ai_call_log (request_id, batch_id, endpoint, outcome, latency_ms, input_tokens,
                            output_tokens, llm_calls)
                        SELECT gen_random_uuid(), :batch, 'TRIAGE',
                            CASE WHEN g % 10 = 0 THEN 'CACHE_HIT' ELSE 'SUCCESS' END, 100 + g % 900, 1000, 200, 1
                        FROM generate_series(1, 5000) g
                        """).param("batch", batchId).update();
        // What autovacuum does on its own after a bulk load, so the planner sees the real sizes.
        jdbc.sql("ANALYZE ingestion_batch, sales_transaction, quarantine_record, correction_log, ai_call_log")
                .update();
    }

    @AfterAll
    void remove() {
        for (String table : new String[] {
            "correction_log", "sales_transaction", "quarantine_record", "ai_call_log", "ingestion_batch"
        }) {
            String key = table.equals("ingestion_batch") ? "id" : "batch_id";
            jdbc.sql("DELETE FROM " + table + " WHERE " + key + " = :batch")
                    .param("batch", batchId)
                    .update();
        }
    }

    @Test
    void ac_15_5_theGlobalScopeAnswersInUnderOneSecond() {
        assertThat(median("")).isLessThan(LIMIT);
    }

    @Test
    void ac_15_5_aWindowAnswersInUnderOneSecond() {
        assertThat(median("from=" + RECEIVED.minusDays(1) + "&to=" + RECEIVED.plusDays(1)))
                .isLessThan(LIMIT);
    }

    @Test
    void ac_15_5_oneBatchAnswersInUnderOneSecond() {
        assertThat(median("batchId=" + batchId)).isLessThan(LIMIT);
    }

    /** One warm-up call, then the median of three. */
    private Duration median(String query) {
        call(query);
        Duration[] times = new Duration[3];
        for (int i = 0; i < times.length; i++) {
            long start = System.nanoTime();
            call(query);
            times[i] = Duration.ofNanos(System.nanoTime() - start);
        }
        Arrays.sort(times);
        return times[1];
    }

    private void call(String query) {
        String body = http.get()
                .uri("/api/v1/metrics/summary?" + query.replace("+", "%2B"))
                .retrieve()
                .body(String.class);
        assertThat(body).contains("\"records\"");
    }
}
