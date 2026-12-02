package com.pipemend.pipeline.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import com.pipemend.pipeline.PostgresTestConfiguration;
import com.pipemend.pipeline.persistence.AiCallLogRepository.Entry;
import com.pipemend.pipeline.persistence.AiCallLogRepository.Outcome;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * pipemend.ai.triage.latency of NFR-09: one sample per row of ai_call_log, tagged success, cache_hit or error, with
 * the latency_ms of the row, never the time the insert took (D285). The registry is shared by the context, so the
 * test compares what each save adds.
 */
@SpringBootTest
@Import(PostgresTestConfiguration.class)
class AiCallLatencyMetricTest {

    @Autowired
    AiCallLogRepository callLog;

    @Autowired
    MeterRegistry meters;

    @Autowired
    JdbcClient jdbc;

    @Test
    void nfr_09_eachCallAddsItsLatencyUnderItsOutcome() {
        UUID batchId = batch();
        Map<String, double[]> before = snapshot();

        save(batchId, Outcome.SUCCESS, 120);
        save(batchId, Outcome.SUCCESS, 80);
        save(batchId, Outcome.CACHE_HIT, 3);
        save(batchId, Outcome.TIMEOUT, 900);
        // CIRCUIT_OPEN is an error too, and its latency is about 0 ms.
        save(batchId, Outcome.CIRCUIT_OPEN, 0);

        Map<String, double[]> after = snapshot();
        assertThat(added(before, after, "success")).containsExactly(2, 200);
        assertThat(added(before, after, "cache_hit")).containsExactly(1, 3);
        assertThat(added(before, after, "error")).containsExactly(2, 900);
    }

    private UUID batch() {
        UUID id = UUID.randomUUID();
        jdbc.sql("""
                        INSERT INTO ingestion_batch (id, source_filename, source_type, source_checksum,
                            source_size_bytes, schema_name, schema_version, status)
                        VALUES (:id, 'latency.csv', 'CSV', :checksum, 1, 'sales_transaction', '1', 'RUNNING')
                        """)
                .param("id", id)
                .param("checksum", id.toString().replace("-", "").repeat(2))
                .update();
        return id;
    }

    private void save(UUID batchId, Outcome outcome, int latencyMs) {
        callLog.save(new Entry(
                UUID.randomUUID(),
                batchId,
                1,
                outcome,
                null,
                null,
                1,
                null,
                latencyMs,
                null,
                null,
                null,
                null,
                null,
                null));
    }

    /** Count and total time in ms, per outcome tag. */
    private Map<String, double[]> snapshot() {
        return Map.of("success", of("success"), "cache_hit", of("cache_hit"), "error", of("error"));
    }

    private double[] of(String outcome) {
        Timer timer = meters.find(AiCallLogRepository.LATENCY_TIMER)
                .tag("outcome", outcome)
                .timer();
        return timer == null
                ? new double[] {0, 0}
                : new double[] {timer.count(), timer.totalTime(TimeUnit.MILLISECONDS)};
    }

    private static double[] added(Map<String, double[]> before, Map<String, double[]> after, String outcome) {
        return new double[] {
            after.get(outcome)[0] - before.get(outcome)[0], after.get(outcome)[1] - before.get(outcome)[1]
        };
    }
}
