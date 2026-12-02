package com.pipemend.pipeline.quarantine;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.InstanceOfAssertFactories.MAP;
import static org.awaitility.Awaitility.await;

import com.pipemend.pipeline.PostgresTestConfiguration;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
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
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/** GET /api/v1/quarantine/{id} over real HTTP (FR-16, AC-16.2, docs/06 B.4). */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(PostgresTestConfiguration.class)
class QuarantineDetailEndpointTest {

    private static final List<String> KEYS = List.of(
            "id",
            "batchId",
            "sourceRowNumber",
            "status",
            "quarantineReason",
            "maxSeverity",
            "summary",
            "rawPayload",
            "violations",
            "aiAnalysis",
            "policyDecision",
            "createdAt");

    @LocalServerPort
    int port;

    @Autowired
    JdbcClient jdbc;

    @Autowired
    JsonMapper json;

    private RestClient http;

    @BeforeEach
    void setUp() {
        http = RestClient.create("http://localhost:" + port);
    }

    @Test
    void ac_16_2_aRecordQuarantinedByARealBatchWithTheAiDownHasNoAnalysis() {
        String csv = "Invoice,StockCode,Description,Quantity,InvoiceDate,Price,Customer ID,Country\n"
                + "536365,85123A,ITEM " + UUID.randomUUID() + ",6,2010-12-01 08:26:00,2.55,17850,Atlantis\n";
        UUID batchId = upload(csv);
        await().atMost(Duration.ofMinutes(1)).until(() -> "COMPLETED".equals(batchStatus(batchId)));
        Map<String, Object> row = jdbc.sql("SELECT id, policy_decision FROM quarantine_record WHERE batch_id = :b")
                .param("b", batchId)
                .query()
                .singleRow();

        Reply reply = get("/api/v1/quarantine/" + row.get("id"));

        assertThat(reply.status()).isEqualTo(200);
        assertThat(reply.body())
                .containsOnlyKeys(KEYS)
                .containsEntry("id", ((Number) row.get("id")).intValue())
                .containsEntry("batchId", batchId.toString())
                .containsEntry("sourceRowNumber", 1)
                .containsEntry("status", "PENDING_REVIEW")
                .containsEntry("quarantineReason", "AI_UNAVAILABLE")
                .containsEntry("maxSeverity", null)
                .containsEntry("aiAnalysis", null)
                .containsEntry("policyDecision", tree(row.get("policy_decision")));
        assertThat((String) reply.body().get("summary")).isNotBlank();
        assertThat((String) reply.body().get("createdAt")).isNotBlank();
        assertThat(reply.body().get("rawPayload")).asInstanceOf(MAP).containsEntry("Country", "Atlantis");
        assertThat(reply.body().get("violations").toString()).contains("country", "INVALID_ENUM_VALUE");
    }

    @Test
    void ac_16_2_everyStoredColumnReachesTheDetailAsStored() {
        UUID batchId = insertBatch();
        String raw = "{\"Invoice\": \"C536391\", \"Quantity\": \"24\"}";
        String violations =
                "[{\"field\": \"_record\", \"errorCode\": \"BUSINESS_RULE_VIOLATION\"," + " \"violationId\": \"v1\"}]";
        String analysis = "{\"recordDecision\": \"NEEDS_HUMAN_REVIEW\", \"meta\": {\"provider\": \"mock\"}}";
        String decision = "{\"approved\": false, \"stage\": \"POLICY\", \"violations\": []}";
        long id = jdbc.sql("""
                        INSERT INTO quarantine_record (batch_id, source_row_number, raw_payload, violations,
                            ai_analysis, summary, max_severity, quarantine_reason, policy_decision, status)
                        VALUES (:batch, 377, CAST(:raw AS jsonb), CAST(:violations AS jsonb),
                            CAST(:analysis AS jsonb), 'A cancellation with a positive quantity.', 'CRITICAL',
                            'POLICY_REJECTED', CAST(:decision AS jsonb), 'RESOLVED')
                        RETURNING id
                        """)
                .param("batch", batchId)
                .param("raw", raw)
                .param("violations", violations)
                .param("analysis", analysis)
                .param("decision", decision)
                .query(Long.class)
                .single();

        Reply reply = get("/api/v1/quarantine/" + id);

        assertThat(reply.status()).isEqualTo(200);
        assertThat(reply.body())
                .containsOnlyKeys(KEYS)
                .containsEntry("batchId", batchId.toString())
                .containsEntry("sourceRowNumber", 377)
                .containsEntry("status", "RESOLVED")
                .containsEntry("quarantineReason", "POLICY_REJECTED")
                .containsEntry("maxSeverity", "CRITICAL")
                .containsEntry("summary", "A cancellation with a positive quantity.")
                .containsEntry("rawPayload", tree(raw))
                .containsEntry("violations", tree(violations))
                .containsEntry("aiAnalysis", tree(analysis))
                .containsEntry("policyDecision", tree(decision));
    }

    @Test
    void d293_anIdWithNoRecordIs404QuarantineNotFound() {
        long missing = jdbc.sql("SELECT coalesce(max(id), 0) + 1000 FROM quarantine_record")
                .query(Long.class)
                .single();

        for (String id : List.of(String.valueOf(missing), "0", "-1")) {
            Reply reply = get("/api/v1/quarantine/" + id);

            assertThat(reply.status()).as(id).isEqualTo(404);
            assertThat(reply.contentType()).as(id).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
            assertThat(reply.body())
                    .as(id)
                    .containsEntry("code", "QUARANTINE_NOT_FOUND")
                    .containsEntry("type", "https://pipemend.dev/problems/quarantine-not-found")
                    .containsEntry("detail", "No quarantined record with id " + id + ".")
                    .containsEntry("instance", "/api/v1/quarantine/" + id);
            assertThat((String) reply.body().get("requestId")).as(id).isNotBlank();
        }
    }

    @Test
    void d293_anIdThatIsNotANumberIs400InvalidParameter() {
        Reply reply = get("/api/v1/quarantine/abc");

        assertThat(reply.status()).isEqualTo(400);
        assertThat(reply.contentType()).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        assertThat(reply.body())
                .containsEntry("code", "INVALID_PARAMETER")
                .containsEntry("detail", "The parameter 'id' has an invalid value.");
        assertThat((String) reply.body().get("requestId")).isNotBlank();
    }

    private Object tree(Object value) {
        return value == null ? null : json.readValue(value.toString(), Object.class);
    }

    // Counts that agree with its one quarantined row: other tests check AC-15.3 over every COMPLETED batch.
    private UUID insertBatch() {
        UUID id = UUID.randomUUID();
        jdbc.sql("""
                        INSERT INTO ingestion_batch (id, source_filename, source_type, source_checksum,
                            source_size_bytes, schema_name, schema_version, status, read_count,
                            quarantined_count)
                        VALUES (:id, 'seed.csv', 'CSV', :checksum, 1, 'sales_transaction', '1', 'COMPLETED', 1, 1)
                        """)
                .param("id", id)
                .param("checksum", id.toString().replace("-", "").repeat(2))
                .update();
        return id;
    }

    private String batchStatus(UUID batchId) {
        return jdbc.sql("SELECT status FROM ingestion_batch WHERE id = :id")
                .param("id", batchId)
                .query(String.class)
                .single();
    }

    private UUID upload(String csv) {
        MultiValueMap<String, Object> form = new LinkedMultiValueMap<>();
        form.add("file", new ByteArrayResource(csv.getBytes(StandardCharsets.UTF_8)) {
            @Override
            public String getFilename() {
                return "quarantine.csv";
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
