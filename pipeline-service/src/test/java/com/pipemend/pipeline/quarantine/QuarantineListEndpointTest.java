package com.pipemend.pipeline.quarantine;

import static org.assertj.core.api.Assertions.assertThat;

import com.pipemend.pipeline.PostgresTestConfiguration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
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

/** GET /api/v1/quarantine over real HTTP with rows written by hand (FR-16, AC-16.1, D290, D291). */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(PostgresTestConfiguration.class)
class QuarantineListEndpointTest {

    @LocalServerPort
    int port;

    @Autowired
    JdbcClient jdbc;

    @Autowired
    JsonMapper json;

    private RestClient http;

    /** A RUNNING batch with four records (D297). */
    private UUID running;

    private long critical;
    private long unclassified;
    private long resolved;
    private long low;

    @BeforeEach
    void setUp() {
        http = RestClient.create("http://localhost:" + port);
        running = batch("RUNNING", 0);
        critical = record(running, 1, "CRITICAL", "AI_REVIEW_REQUIRED", "PENDING_REVIEW");
        unclassified = record(running, 2, null, "AI_UNAVAILABLE", "PENDING_REVIEW");
        resolved = record(running, 3, "CRITICAL", "POLICY_REJECTED", "RESOLVED");
        low = record(running, 4, "LOW", "AI_REVIEW_REQUIRED", "DISCARDED");
    }

    @Test
    void ac_16_1_theElementHasTheKeysOfP6AndNoJsonbColumn() {
        Map<String, Object> element = content(list("batchId=" + running)).getFirst();

        assertThat(element)
                .containsOnlyKeys(
                        "id",
                        "batchId",
                        "sourceRowNumber",
                        "status",
                        "quarantineReason",
                        "maxSeverity",
                        "summary",
                        "createdAt")
                .containsEntry("id", (int) critical)
                .containsEntry("batchId", running.toString())
                .containsEntry("sourceRowNumber", 1)
                .containsEntry("status", "PENDING_REVIEW")
                .containsEntry("quarantineReason", "AI_REVIEW_REQUIRED")
                .containsEntry("maxSeverity", "CRITICAL")
                .containsEntry("summary", "seeded summary 1");
        assertThat((String) element.get("createdAt")).isNotBlank();
    }

    @Test
    void ac_15_6_unclassifiedSelectsTheRecordsWithoutSeverity() {
        Map<String, Object> page = list("batchId=" + running + "&severity=UNCLASSIFIED");

        assertThat(ids(page)).containsExactly(unclassified);
        assertThat(content(page).getFirst()).containsEntry("maxSeverity", null);
        assertThat(ids(list("batchId=" + running + "&severity=UNCLASSIFIED&reason=AI_REVIEW_REQUIRED")))
                .isEmpty();
    }

    @Test
    void ac_16_1_eachFilterNarrowsTheListAndTheyCombineWithAnd() {
        String batch = "batchId=" + running;
        UUID other = batch("RUNNING", 0);
        long elsewhere = record(other, 1, "CRITICAL", "AI_REVIEW_REQUIRED", "PENDING_REVIEW");

        assertThat(ids(list(batch))).containsExactly(critical, unclassified, resolved, low);
        assertThat(ids(list(batch + "&severity=CRITICAL"))).containsExactly(critical, resolved);
        assertThat(ids(list(batch + "&reason=AI_REVIEW_REQUIRED"))).containsExactly(critical, low);
        assertThat(ids(list(batch + "&status=PENDING_REVIEW"))).containsExactly(critical, unclassified);
        assertThat(ids(list(batch + "&severity=CRITICAL&reason=AI_REVIEW_REQUIRED&status=PENDING_REVIEW")))
                .containsExactly(critical);
        assertThat(ids(list(batch + "&severity=LOW&status=PENDING_REVIEW"))).isEmpty();
        assertThat(ids(list("batchId=" + other))).containsExactly(elsewhere);
    }

    @Test
    void ac_16_1_totalElementsCountsOnlyTheFilteredRecords() {
        Map<String, Object> page = list("batchId=" + running + "&severity=CRITICAL&size=1");

        assertThat(ids(page)).containsExactly(critical);
        assertThat(page)
                .containsEntry("page", 0)
                .containsEntry("size", 1)
                .containsEntry("totalElements", 2)
                .containsEntry("totalPages", 2);
    }

    @Test
    void d290_theListIsOrderedByIdAndStableAcrossPages() {
        Map<String, Object> first = list("batchId=" + running + "&size=3&page=0");
        Map<String, Object> second = list("batchId=" + running + "&size=3&page=1");

        assertThat(ids(first)).containsExactly(critical, unclassified, resolved);
        assertThat(ids(second)).containsExactly(low);
        assertThat(first).containsEntry("totalElements", 4).containsEntry("totalPages", 2);
    }

    @Test
    void d297_recordsOfACompletedBatchAreListedToo() {
        UUID completed = batch("COMPLETED", 1);
        long id = record(completed, 1, "HIGH", "VERIFICATION_FAILED", "PENDING_REVIEW");

        assertThat(ids(list("batchId=" + completed))).containsExactly(id);
    }

    @Test
    void d291_aFilterOrPageOutsideItsValuesIsAnInvalidParameter() {
        for (String query : List.of(
                "severity=critical",
                "severity=NONE",
                "reason=ai_unavailable",
                "reason=SCHEMA_DRIFT_UNRESOLVED",
                "status=pending_review",
                "status=OPEN",
                "page=-1",
                "size=0",
                "size=201",
                "batchId=not-a-uuid")) {
            Reply reply = get("/api/v1/quarantine?" + query);

            assertThat(reply.status()).as(query).isEqualTo(400);
            assertThat(reply.contentType()).as(query).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
            assertThat(reply.body()).as(query).containsEntry("code", "INVALID_PARAMETER");
            assertThat((String) reply.body().get("requestId")).as(query).isNotBlank();
        }
    }

    @Test
    void d292_aBatchIdThatNamesNoBatchIsNotFound() {
        UUID unknown = UUID.randomUUID();

        Reply reply = get("/api/v1/quarantine?batchId=" + unknown);

        assertThat(reply.status()).isEqualTo(404);
        assertThat(reply.body())
                .containsEntry("code", "BATCH_NOT_FOUND")
                .containsEntry("detail", "No batch with id " + unknown + ".");
    }

    private Map<String, Object> list(String query) {
        Reply reply = get("/api/v1/quarantine?" + query);
        assertThat(reply.status()).as(query).isEqualTo(200);
        return reply.body();
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> content(Map<String, Object> page) {
        return (List<Map<String, Object>>) page.get("content");
    }

    private static List<Long> ids(Map<String, Object> page) {
        return content(page).stream()
                .map(e -> ((Number) e.get("id")).longValue())
                .toList();
    }

    // Counts that agree with its rows: other tests check AC-15.3 over every COMPLETED batch.
    private UUID batch(String status, int quarantined) {
        UUID id = UUID.randomUUID();
        jdbc.sql("""
                        INSERT INTO ingestion_batch (id, source_filename, source_type, source_checksum,
                            source_size_bytes, schema_name, schema_version, status, read_count, quarantined_count)
                        VALUES (:id, 'seed.csv', 'CSV', :checksum, 1, 'sales_transaction', '1', :status, :count,
                            :count)
                        """)
                .param("id", id)
                .param("checksum", id.toString().replace("-", "").repeat(2))
                .param("status", status)
                .param("count", quarantined)
                .update();
        return id;
    }

    private long record(UUID batchId, int row, @Nullable String severity, String reason, String status) {
        return jdbc.sql("""
                        INSERT INTO quarantine_record (batch_id, source_row_number, raw_payload, violations,
                            summary, max_severity, quarantine_reason, status)
                        VALUES (:batch, :row, '{"Invoice": "536365"}', '[]', :summary, :severity, :reason, :status)
                        RETURNING id
                        """)
                .param("batch", batchId)
                .param("row", row)
                .param("summary", "seeded summary " + row)
                .param("severity", severity)
                .param("reason", reason)
                .param("status", status)
                .query(Long.class)
                .single();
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

    private record Reply(int status, String contentType, Map<String, Object> body) {}
}
