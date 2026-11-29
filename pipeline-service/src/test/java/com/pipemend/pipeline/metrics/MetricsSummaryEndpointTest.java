package com.pipemend.pipeline.metrics;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.InstanceOfAssertFactories.MAP;

import com.pipemend.pipeline.PostgresTestConfiguration;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.client.RestClient;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * GET /api/v1/metrics/summary over real HTTP (FR-15). The PostgreSQL container is shared by the whole suite, so each
 * test seeds its batches inside a window of its own, in 2001, and asks for that window (D278). The expected numbers
 * are written by hand from the seeded rows, never read back through the code under test.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(PostgresTestConfiguration.class)
class MetricsSummaryEndpointTest {

    private static final AtomicInteger WINDOWS = new AtomicInteger();

    @LocalServerPort
    int port;

    @Autowired
    JdbcClient jdbc;

    @Autowired
    JsonMapper json;

    private RestClient http;
    private MetricsSeed seed;
    private OffsetDateTime from;
    private OffsetDateTime to;

    /** A batch of every status, so the COMPLETED-only rule of docs/06 B.3 (P1) shows. */
    private record Seeded(UUID completed, UUID failed, UUID running, UUID rejected) {}

    @BeforeEach
    void setUp() {
        http = RestClient.create("http://localhost:" + port);
        seed = new MetricsSeed(jdbc);
        from = OffsetDateTime.of(2001, 1, 1, 0, 0, 0, 0, ZoneOffset.UTC).plusDays(WINDOWS.getAndIncrement());
        to = from.plusDays(1);
    }

    private Seeded seedEveryStatus() {
        // read 6 = 2 DIRECT + 2 AUTO_CORRECTED + 2 quarantined, one of them without AI analysis (AC-15.6).
        UUID completed = seed.batch("COMPLETED", from.plusHours(1), 6);
        seed.loaded(completed, 1, "DIRECT");
        seed.loaded(completed, 2, "DIRECT");
        seed.loaded(completed, 3, "AUTO_CORRECTED");
        seed.loaded(completed, 4, "AUTO_CORRECTED");
        seed.quarantined(completed, 5, "AI_REVIEW_REQUIRED", "HIGH");
        seed.quarantined(completed, 6, "AI_UNAVAILABLE", null);
        // One record with two corrected fields: corrections >= autoCorrected.
        seed.corrected(completed, 3, "invoice_no", "TRIM");
        seed.corrected(completed, 4, "invoice_date", "PARSE_DATE");
        seed.corrected(completed, 4, "country", "MAP_TO_ENUM");
        seed.aiCall(completed, "SUCCESS", 100, 10, 5, 1);
        seed.aiCall(completed, "SUCCESS", 300, 20, 6, 2);
        seed.aiCall(completed, "CACHE_HIT", 1, null, null, 0);
        seed.aiCall(completed, "TIMEOUT", 900, null, null, null);
        seed.aiCall(completed, "CIRCUIT_OPEN", 2, null, null, null);
        seed.aiCall(completed, "INVALID_RESPONSE", 500, 7, 3, 2);

        UUID clean = seed.batch("COMPLETED", from.plusHours(2), 3);
        for (int row = 1; row <= 3; row++) {
            seed.loaded(clean, row, "DIRECT");
        }

        // Rows of a FAILED and of a RUNNING batch: in the window, but outside the global and window scopes (P1).
        UUID failed = seed.batch("FAILED", from.plusHours(3), 5);
        seed.loaded(failed, 1, "AUTO_CORRECTED");
        seed.corrected(failed, 1, "unit_price", "PARSE_NUMBER");
        seed.quarantined(failed, 2, "POLICY_REJECTED", "MEDIUM");
        seed.aiCall(failed, "SUCCESS", 7000, 50, 50, 1);
        UUID running = seed.batch("RUNNING", from.plusHours(4), 4);
        seed.loaded(running, 1, "DIRECT");
        seed.quarantined(running, 2, "AI_BUDGET_EXCEEDED", "LOW");
        seed.aiCall(running, "UNAVAILABLE", 8000, null, null, null);
        seed.batch("RECEIVED", from.plusHours(5), 0);
        UUID rejected = seed.batch("REJECTED", from.plusHours(6), 0);
        return new Seeded(completed, failed, running, rejected);
    }

    @Test
    void ac_15_1_ac_15_3_theWindowCountsOnlyItsCompletedBatchesAndEverySumAgrees() {
        seedEveryStatus();

        Map<String, Object> metrics = summary(window()).body();

        assertThat(metrics.get("batches"))
                .isEqualTo(Map.of("total", 6, "completed", 2, "failed", 1, "rejected", 1, "running", 2));
        assertThat(metrics.get("records"))
                .isEqualTo(Map.of(
                        "read", 9,
                        "loadedDirect", 5,
                        "autoCorrected", 2,
                        "quarantined", 2,
                        "directRate", 0.5556,
                        "autoCorrectionRate", 0.2222,
                        "quarantineRate", 0.2222));
        assertThat(metrics.get("quarantineBySeverity"))
                .isEqualTo(ordered("LOW", 0, "MEDIUM", 0, "HIGH", 1, "CRITICAL", 0, "UNCLASSIFIED", 1));
        assertThat(metrics.get("quarantineByReason"))
                .isEqualTo(ordered(
                        "AI_REVIEW_REQUIRED", 1,
                        "POLICY_REJECTED", 0,
                        "VERIFICATION_FAILED", 0,
                        "REVALIDATION_FAILED", 0,
                        "AI_UNAVAILABLE", 1,
                        "AI_INVALID_RESPONSE", 0,
                        "AI_BUDGET_EXCEEDED", 0,
                        "PROCESSING_ERROR", 0));
        assertThat(metrics.get("corrections")).isEqualTo(3);
        assertThat(metrics.get("correctionsByOperation"))
                .isEqualTo(ordered(
                        "TRIM",
                        1,
                        "NORMALIZE_CASE",
                        0,
                        "PARSE_DATE",
                        1,
                        "PARSE_NUMBER",
                        0,
                        "MAP_TO_ENUM",
                        1,
                        "NULLIFY_TOKEN",
                        0));
        assertThat(metrics.get("correctionsByField"))
                .isEqualTo(ordered(
                        "invoice_no",
                        1,
                        "stock_code",
                        0,
                        "description",
                        0,
                        "quantity",
                        0,
                        "invoice_date",
                        1,
                        "unit_price",
                        0,
                        "customer_id",
                        0,
                        "country",
                        1));
        // D276: in the order of each catalogue.
        assertThat(map(metrics.get("quarantineBySeverity")).keySet())
                .containsExactly("LOW", "MEDIUM", "HIGH", "CRITICAL", "UNCLASSIFIED");
        assertThat(map(metrics.get("correctionsByField")).keySet())
                .containsExactly(
                        "invoice_no",
                        "stock_code",
                        "description",
                        "quantity",
                        "invoice_date",
                        "unit_price",
                        "customer_id",
                        "country");
        assertSumsAgree(metrics);
    }

    @Test
    void ac_08_6_aiCallsAreEveryCallWithoutACacheHitAndTheLatencyLeavesOutCacheHitsAndOpenCircuits() {
        seedEveryStatus();

        Map<String, Object> ai = map(summary(window()).body().get("ai"));

        // calls: SUCCESS x2, TIMEOUT, CIRCUIT_OPEN, INVALID_RESPONSE. Latency over 100, 300, 500 and 900:
        // the mean is 450 and percentile_cont(0.95) is 500 + 0.85 x 400 = 840.
        assertThat(ai)
                .isEqualTo(Map.of(
                        "calls", 5,
                        "cacheHits", 1,
                        "failures", 3,
                        "avgLatencyMs", 450,
                        "p95LatencyMs", 840,
                        "inputTokens", 37,
                        "outputTokens", 14,
                        "llmCalls", 5));
    }

    @Test
    void p1_withABatchIdAFailedOrRunningBatchCountsItsOwnRows() {
        Seeded batches = seedEveryStatus();

        Map<String, Object> failed = summary("batchId=" + batches.failed()).body();
        Map<String, Object> running = summary("batchId=" + batches.running()).body();

        assertThat(failed.get("batches"))
                .isEqualTo(Map.of("total", 1, "completed", 0, "failed", 1, "rejected", 0, "running", 0));
        assertThat(failed.get("records"))
                .asInstanceOf(MAP)
                .containsEntry("read", 5)
                .containsEntry("loadedDirect", 0)
                .containsEntry("autoCorrected", 1)
                .containsEntry("quarantined", 1);
        assertThat(failed.get("corrections")).isEqualTo(1);
        assertThat(map(failed.get("ai"))).containsEntry("calls", 1).containsEntry("avgLatencyMs", 7000);
        assertThat(running.get("batches"))
                .isEqualTo(Map.of("total", 1, "completed", 0, "failed", 0, "rejected", 0, "running", 1));
        assertThat(running.get("records"))
                .asInstanceOf(MAP)
                .containsEntry("read", 4)
                .containsEntry("loadedDirect", 1)
                .containsEntry("quarantined", 1);
        assertThat(map(running.get("quarantineBySeverity"))).containsEntry("LOW", 1);
        assertThat(map(running.get("ai"))).containsEntry("calls", 1).containsEntry("failures", 1);
    }

    @Test
    void ac_08_6_whileABatchRunsItsDetailAndItsMetricsCountTheSameAiCalls() {
        // B.2 counts the rows of a batch that is not COMPLETED (BATCH_VIEW); the metrics, with batchId, too (D277).
        UUID running = seed.batch("RUNNING", from.plusHours(1), 3);
        seed.aiCall(running, "SUCCESS", 100, 1, 1, 1);
        seed.aiCall(running, "UNAVAILABLE", 5, null, null, null);
        seed.aiCall(running, "CACHE_HIT", 1, null, null, 0);

        Map<String, Object> batch = get("/api/v1/ingestions/" + running).body();
        Map<String, Object> ai = map(summary("batchId=" + running).body().get("ai"));

        assertThat(batch.get("aiCalls")).isEqualTo(2);
        assertThat(ai.get("calls")).isEqualTo(batch.get("aiCalls"));
    }

    @Test
    void ac_15_2_fromIsIncludedAndToIsNot() {
        UUID atFrom = seed.batch("COMPLETED", from, 1);
        seed.loaded(atFrom, 1, "DIRECT");
        UUID atTo = seed.batch("COMPLETED", to, 1);
        seed.loaded(atTo, 1, "DIRECT");

        Map<String, Object> metrics = summary(window()).body();

        assertThat(map(metrics.get("batches"))).containsEntry("total", 1).containsEntry("completed", 1);
        assertThat(map(metrics.get("records"))).containsEntry("read", 1).containsEntry("loadedDirect", 1);
        Map<String, Object> scope = map(metrics.get("scope"));
        assertThat(scope).containsEntry("batchId", null);
        assertThat(OffsetDateTime.parse((String) scope.get("from")).toInstant()).isEqualTo(from.toInstant());
        assertThat(OffsetDateTime.parse((String) scope.get("to")).toInstant()).isEqualTo(to.toInstant());
    }

    @Test
    void p4_aScopeWithNothingReadHasZeroRatesNoLatencyAndEveryKey() {
        Seeded batches = seedEveryStatus();

        Map<String, Object> metrics = summary("batchId=" + batches.rejected()).body();

        assertThat(metrics.get("records"))
                .isEqualTo(Map.of(
                        "read", 0,
                        "loadedDirect", 0,
                        "autoCorrected", 0,
                        "quarantined", 0,
                        "directRate", 0.0,
                        "autoCorrectionRate", 0.0,
                        "quarantineRate", 0.0));
        Map<String, Object> ai = map(metrics.get("ai"));
        assertThat(ai)
                .containsEntry("calls", 0)
                .containsEntry("avgLatencyMs", null)
                .containsEntry("p95LatencyMs", null);
        assertThat(map(metrics.get("quarantineBySeverity")))
                .hasSize(5)
                .allSatisfy((key, value) -> assertThat(value).isEqualTo(0));
        assertThat(map(metrics.get("quarantineByReason"))).hasSize(8);
        assertThat(map(metrics.get("correctionsByOperation"))).hasSize(6);
        assertThat(map(metrics.get("correctionsByField"))).hasSize(8);
    }

    @Test
    void ac_15_3_theGlobalScopeAgreesWithItself() {
        seedEveryStatus();

        assertSumsAgree(summary("").body());
    }

    @Test
    void ac_14_4_anUnknownBatchIsNotFound() {
        assertProblem(summary("batchId=" + UUID.randomUUID()), 404, "BATCH_NOT_FOUND");
    }

    @Test
    void p4_aWindowThatIsEmptyOrBackwardsIsAnInvalidParameter() {
        assertProblem(summary("from=" + from + "&to=" + from), 400, "INVALID_PARAMETER");
        assertProblem(summary("from=" + to + "&to=" + from), 400, "INVALID_PARAMETER");
    }

    @Test
    void docs06B_aMalformedDateOrBatchIdIsAnInvalidParameter() {
        assertProblem(summary("from=yesterday"), 400, "INVALID_PARAMETER");
        assertProblem(summary("to=2010-12-01"), 400, "INVALID_PARAMETER");
        assertProblem(summary("batchId=not-a-uuid"), 400, "INVALID_PARAMETER");
    }

    private static void assertSumsAgree(Map<String, Object> metrics) {
        Map<String, Object> records = map(metrics.get("records"));
        long quarantined = number(records.get("quarantined"));
        long corrections = number(metrics.get("corrections"));
        assertThat(number(records.get("read")))
                .isEqualTo(number(records.get("loadedDirect")) + number(records.get("autoCorrected")) + quarantined);
        assertThat(sum(metrics.get("quarantineBySeverity"))).isEqualTo(quarantined);
        assertThat(sum(metrics.get("quarantineByReason"))).isEqualTo(quarantined);
        assertThat(sum(metrics.get("correctionsByOperation"))).isEqualTo(corrections);
        assertThat(sum(metrics.get("correctionsByField"))).isEqualTo(corrections);
        assertThat(corrections).isGreaterThanOrEqualTo(number(records.get("autoCorrected")));
    }

    private String window() {
        return "from=" + from + "&to=" + to;
    }

    private record Reply(int status, String contentType, Map<String, Object> body) {}

    private Reply summary(String query) {
        return get("/api/v1/metrics/summary?" + query.replace("+", "%2B"));
    }

    private Reply get(String uri) {
        return http.get()
                .uri(uri)
                .exchange((request, response) -> new Reply(
                        response.getStatusCode().value(),
                        String.valueOf(response.getHeaders().getContentType()),
                        json.readValue(
                                response.getBody().readAllBytes(), new TypeReference<Map<String, Object>>() {})));
    }

    private static void assertProblem(Reply reply, int status, String code) {
        assertThat(reply.status()).isEqualTo(status);
        assertThat(reply.contentType()).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        assertThat(reply.body()).containsEntry("code", code);
        assertThat((String) reply.body().get("requestId")).isNotBlank();
    }

    private static Map<String, Object> ordered(Object... keysAndValues) {
        Map<String, Object> map = new LinkedHashMap<>();
        for (int i = 0; i < keysAndValues.length; i += 2) {
            map.put((String) keysAndValues[i], keysAndValues[i + 1]);
        }
        return map;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> map(Object value) {
        return (Map<String, Object>) value;
    }

    private static long number(Object value) {
        return ((Number) value).longValue();
    }

    private static long sum(Object counts) {
        return map(counts).values().stream()
                .mapToLong(MetricsSummaryEndpointTest::number)
                .sum();
    }
}
