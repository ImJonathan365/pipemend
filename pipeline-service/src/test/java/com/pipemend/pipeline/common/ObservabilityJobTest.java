package com.pipemend.pipeline.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.pipemend.pipeline.PostgresTestConfiguration;
import com.pipemend.pipeline.batch.IngestionJobConfiguration;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;

/**
 * The meters of NFR-09 after the real job, with ai-service down: what they add equals what the tables hold for the
 * batch. The context, and so its registry, is this test's own: no other test launches a job in it. Its startup
 * reconciliation may still launch jobs for batches other tests left behind, so the test compares deltas taken while
 * no job execution runs.
 */
// The property only gives the test a context of its own; nothing reads it.
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "pipemend-test.context=observability")
@Import(PostgresTestConfiguration.class)
class ObservabilityJobTest {

    private static final String HEADER =
            "Invoice,StockCode,Description,Quantity,InvoiceDate,Price,Customer ID,Country\n";

    @LocalServerPort
    int port;

    @Autowired
    MeterRegistry meters;

    @Autowired
    JdbcClient jdbc;

    @Autowired
    JobRepository jobs;

    @Test
    void nfr_09_theMetersOfABatchAreWhatItsTablesHold() {
        RestClient http = RestClient.create("http://localhost:" + port);
        await().atMost(Duration.ofMinutes(1)).until(this::noJobRuns);
        Map<String, Double> before = snapshot();

        String item = "ITEM " + UUID.randomUUID();
        String csv = HEADER
                + "536365,85123A," + item + ",6,2010-12-01 08:26:00,2.55,17850,United Kingdom\n"
                + "536366,85123A," + item + ",2,2010-12-01 08:28:00,2.55,17850,United Kingdom\n"
                + "536367,85123A," + item + ",3,2010-12-01 08:30:00,2.55,17850,United Kingdom\n"
                + "536368,85123A," + item + ",6,2010-12-01 08:26:00,2.55,17850,Atlantis\n"
                + "536369,85123A," + item + ",6 units,2010-12-01 08:26:00,2.55,17850,United Kingdom\n";
        UUID batchId = upload(http, csv);
        await().atMost(Duration.ofMinutes(1)).until(() -> "COMPLETED".equals(status(batchId)));
        // The job's end time is written after afterJob, which records the batch duration.
        await().atMost(Duration.ofMinutes(1)).until(this::noJobRuns);
        Map<String, Double> after = snapshot();

        Map<String, Object> batch = jdbc.sql("""
                        SELECT direct_count, auto_corrected_count, quarantined_count FROM ingestion_batch
                        WHERE id = :id
                        """).param("id", batchId).query().singleRow();
        long calls = jdbc.sql("SELECT count(*) FROM ai_call_log WHERE batch_id = :id")
                .param("id", batchId)
                .query(Long.class)
                .single();
        assertThat(batch).containsEntry("direct_count", 3).containsEntry("quarantined_count", 2);
        assertThat(delta(before, after, "direct")).isEqualTo(3);
        assertThat(delta(before, after, "auto_corrected")).isZero();
        assertThat(delta(before, after, "quarantined")).isEqualTo(2);
        assertThat(delta(before, after, "AI_UNAVAILABLE")).isEqualTo(2);
        assertThat(delta(before, after, "error")).isEqualTo(calls);
        assertThat(delta(before, after, "batches")).isEqualTo(1);
        assertThat(http.get()
                        .uri("/actuator/metrics/pipemend.records.processed")
                        .retrieve()
                        .toBodilessEntity()
                        .getStatusCode()
                        .value())
                .isEqualTo(200);
    }

    private Map<String, Double> snapshot() {
        return Map.of(
                "direct", counter("pipemend.records.processed", "outcome", "direct"),
                "auto_corrected", counter("pipemend.records.processed", "outcome", "auto_corrected"),
                "quarantined", counter("pipemend.records.processed", "outcome", "quarantined"),
                "AI_UNAVAILABLE", counter("pipemend.quarantine", "reason", "AI_UNAVAILABLE"),
                "error",
                        timerCount(meters.find("pipemend.ai.triage.latency")
                                .tag("outcome", "error")
                                .timer()),
                "batches", timerCount(meters.find("pipemend.batch.duration").timer()));
    }

    private double counter(String name, String tag, String value) {
        Counter counter = meters.find(name).tag(tag, value).counter();
        return counter == null ? 0 : counter.count();
    }

    private static double timerCount(Timer timer) {
        return timer == null ? 0 : timer.count();
    }

    private static double delta(Map<String, Double> before, Map<String, Double> after, String key) {
        return after.get(key) - before.get(key);
    }

    // Job executions, not ingestion_batch rows: other tests seed RUNNING batches that no job will ever end.
    private boolean noJobRuns() {
        return jobs.findRunningJobExecutions(IngestionJobConfiguration.JOB_NAME).isEmpty();
    }

    private String status(UUID batchId) {
        return jdbc.sql("SELECT status FROM ingestion_batch WHERE id = :id")
                .param("id", batchId)
                .query(String.class)
                .single();
    }

    private static UUID upload(RestClient http, String csv) {
        MultiValueMap<String, Object> form = new LinkedMultiValueMap<>();
        form.add("file", new ByteArrayResource(csv.getBytes(StandardCharsets.UTF_8)) {
            @Override
            public String getFilename() {
                return "observability.csv";
            }
        });
        String location = http.post()
                .uri("/api/v1/ingestions")
                .contentType(MediaType.MULTIPART_FORM_DATA)
                .body(form)
                .retrieve()
                .toBodilessEntity()
                .getHeaders()
                .getLocation()
                .toString();
        return UUID.fromString(location.substring(location.lastIndexOf('/') + 1));
    }
}
