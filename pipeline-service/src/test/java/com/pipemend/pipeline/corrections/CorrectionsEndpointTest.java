package com.pipemend.pipeline.corrections;

import static org.assertj.core.api.Assertions.assertThat;

import com.pipemend.pipeline.PostgresTestConfiguration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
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

/** GET /api/v1/corrections over real HTTP with rows written by hand (FR-16, AC-16.3, docs/06 B.5). */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(PostgresTestConfiguration.class)
class CorrectionsEndpointTest {

    @LocalServerPort
    int port;

    @Autowired
    JdbcClient jdbc;

    @Autowired
    JsonMapper json;

    private RestClient http;

    /** A RUNNING batch with three corrections over two rows (D297). */
    private UUID running;

    /** A COMPLETED batch whose only corrected row has the same number as the first row of the other one. */
    private UUID completed;

    private final List<Long> runningIds = new ArrayList<>();
    private long completedId;

    @BeforeEach
    void setUp() {
        http = RestClient.create("http://localhost:" + port);
        running = batch("RUNNING", 0, 0);
        completed = batch("COMPLETED", 1, 1);
        sale(running, 1);
        sale(running, 2);
        sale(completed, 1);
        runningIds.add(correction(running, 1, "invoice_no", "TRIM", "0.990"));
        runningIds.add(correction(running, 1, "country", "MAP_TO_ENUM", "0.960"));
        runningIds.add(correction(running, 2, "unit_price", "PARSE_NUMBER", "0.950"));
        completedId = correction(completed, 1, "country", "MAP_TO_ENUM", "0.960");
    }

    @Test
    void ac_16_3_eachFilterNarrowsTheListAndTheyCombineWithAnd() {
        assertThat(ids(list("batchId=" + running))).containsExactlyElementsOf(runningIds);
        assertThat(ids(list("batchId=" + running + "&field=country"))).containsExactly(runningIds.get(1));
        assertThat(ids(list("batchId=" + running + "&operation=PARSE_NUMBER"))).containsExactly(runningIds.get(2));
        assertThat(ids(list("batchId=" + completed + "&field=country&operation=MAP_TO_ENUM")))
                .containsExactly(completedId);
        assertThat(ids(list("batchId=" + completed + "&field=invoice_no"))).isEmpty();
        assertThat(ids(list("field=country&operation=MAP_TO_ENUM&size=200")))
                .contains(runningIds.get(1), completedId)
                .doesNotContain(runningIds.get(0), runningIds.get(2));
    }

    @Test
    void d290_theListIsOrderedByIdAndStableAcrossPages() {
        Map<String, Object> first = list("batchId=" + running + "&size=2&page=0");
        Map<String, Object> second = list("batchId=" + running + "&size=2&page=1");

        assertThat(ids(first)).containsExactly(runningIds.get(0), runningIds.get(1));
        assertThat(ids(second)).containsExactly(runningIds.get(2));
        assertThat(first)
                .containsEntry("page", 0)
                .containsEntry("size", 2)
                .containsEntry("totalElements", 3)
                .containsEntry("totalPages", 2);
        assertThat(second).containsEntry("totalElements", 3);
    }

    @Test
    void ac_16_3_theSalesTransactionIdIsTheRowOfTheSameBatch() {
        Map<String, Object> fromRunning =
                content(list("batchId=" + running + "&field=country")).getFirst();
        Map<String, Object> fromCompleted =
                content(list("batchId=" + completed)).getFirst();

        assertThat(number(fromRunning.get("salesTransactionId"))).isEqualTo(saleId(running, 1));
        assertThat(number(fromCompleted.get("salesTransactionId"))).isEqualTo(saleId(completed, 1));
        assertThat(saleId(running, 1)).isNotEqualTo(saleId(completed, 1));
    }

    @Test
    void ac_16_3_everyColumnReachesItsFieldOfB5() {
        UUID request = jdbc.sql("SELECT ai_request_id FROM correction_log WHERE id = :id")
                .param("id", completedId)
                .query(UUID.class)
                .single();

        Map<String, Object> element = content(list("batchId=" + completed)).getFirst();

        assertThat(element)
                .containsOnlyKeys(
                        "id",
                        "batchId",
                        "sourceRowNumber",
                        "salesTransactionId",
                        "field",
                        "errorCode",
                        "operation",
                        "operationParams",
                        "originalValue",
                        "correctedValue",
                        "confidence",
                        "severity",
                        "aiExplanation",
                        "ai",
                        "appliedAt")
                .containsEntry("batchId", completed.toString())
                .containsEntry("sourceRowNumber", 1)
                .containsEntry("field", "country")
                .containsEntry("errorCode", "INVALID_ENUM_VALUE")
                .containsEntry("operation", "MAP_TO_ENUM")
                .containsEntry("operationParams", Map.of("alias", "UK"))
                .containsEntry("originalValue", "UK")
                .containsEntry("correctedValue", "United Kingdom")
                .containsEntry("confidence", 0.96)
                .containsEntry("severity", "LOW")
                .containsEntry("aiExplanation", "seeded explanation")
                .containsEntry(
                        "ai",
                        Map.of(
                                "provider",
                                "mock",
                                "model",
                                "test-model",
                                "promptVersion",
                                "triage_v1",
                                "requestId",
                                request.toString()));
        assertThat((String) element.get("appliedAt")).isNotBlank();
    }

    @Test
    void d295_confidenceHasNoTrailingZerosAndNoExponent() {
        UUID batch = batch("RUNNING", 0, 0);
        sale(batch, 1);
        correction(batch, 1, "invoice_no", "TRIM", "0.970");
        correction(batch, 1, "country", "MAP_TO_ENUM", "1.000");
        correction(batch, 1, "unit_price", "PARSE_NUMBER", "0.000");

        String body = http.get()
                .uri("/api/v1/corrections?batchId=" + batch)
                .retrieve()
                .body(String.class);

        assertThat(body)
                .contains("\"confidence\":0.97,", "\"confidence\":1,", "\"confidence\":0,")
                .doesNotContain("0.970", "1.000", "0.000", "1.0,", "0.0,", "E-", "E+");
    }

    @Test
    void d291_aFilterOrPageOutsideItsValuesIsAnInvalidParameter() {
        for (String query : List.of(
                "field=Country",
                "field=_record",
                "field=anything",
                "operation=trim",
                "operation=SPLIT",
                "page=-1",
                "size=0",
                "size=201",
                "batchId=not-a-uuid")) {
            Reply reply = get("/api/v1/corrections?" + query);

            assertThat(reply.status()).as(query).isEqualTo(400);
            assertThat(reply.contentType()).as(query).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
            assertThat(reply.body()).as(query).containsEntry("code", "INVALID_PARAMETER");
            assertThat((String) reply.body().get("requestId")).as(query).isNotBlank();
        }
    }

    @Test
    void d292_aBatchIdThatNamesNoBatchIsNotFound() {
        UUID unknown = UUID.randomUUID();

        Reply reply = get("/api/v1/corrections?batchId=" + unknown);

        assertThat(reply.status()).isEqualTo(404);
        assertThat(reply.body())
                .containsEntry("code", "BATCH_NOT_FOUND")
                .containsEntry("detail", "No batch with id " + unknown + ".");
    }

    private Map<String, Object> list(String query) {
        Reply reply = get("/api/v1/corrections?" + query);
        assertThat(reply.status()).as(query).isEqualTo(200);
        return reply.body();
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> content(Map<String, Object> page) {
        return (List<Map<String, Object>>) page.get("content");
    }

    private static List<Long> ids(Map<String, Object> page) {
        return content(page).stream().map(e -> number(e.get("id"))).toList();
    }

    private static long number(Object value) {
        return ((Number) value).longValue();
    }

    // Counts that agree with its rows: other tests check AC-15.3 over every COMPLETED batch.
    private UUID batch(String status, int read, int autoCorrected) {
        UUID id = UUID.randomUUID();
        jdbc.sql("""
                        INSERT INTO ingestion_batch (id, source_filename, source_type, source_checksum,
                            source_size_bytes, schema_name, schema_version, status, read_count, auto_corrected_count)
                        VALUES (:id, 'seed.csv', 'CSV', :checksum, 1, 'sales_transaction', '1', :status, :read,
                            :auto)
                        """)
                .param("id", id)
                .param("checksum", id.toString().replace("-", "").repeat(2))
                .param("status", status)
                .param("read", read)
                .param("auto", autoCorrected)
                .update();
        return id;
    }

    private void sale(UUID batchId, int row) {
        jdbc.sql("""
                        INSERT INTO sales_transaction (batch_id, source_row_number, invoice_no, is_cancellation,
                            stock_code, quantity, invoice_date, unit_price, line_total, country, load_origin)
                        VALUES (:batch, :row, '536365', false, '85123A', 1, TIMESTAMP '2010-12-01 08:26:00', 2.55,
                            2.55, 'United Kingdom', 'AUTO_CORRECTED')
                        """).param("batch", batchId).param("row", row).update();
    }

    private long saleId(UUID batchId, int row) {
        return jdbc.sql("SELECT id FROM sales_transaction WHERE batch_id = :batch AND source_row_number = :row")
                .param("batch", batchId)
                .param("row", row)
                .query(Long.class)
                .single();
    }

    private long correction(UUID batchId, int row, String field, String operation, String confidence) {
        return jdbc.sql("""
                        INSERT INTO correction_log (batch_id, source_row_number, field_name, error_code, operation,
                            operation_params, original_value, corrected_value, confidence, severity, ai_explanation,
                            ai_provider, ai_model, prompt_version, ai_request_id)
                        VALUES (:batch, :row, :field, 'INVALID_ENUM_VALUE', :operation, '{"alias": "UK"}', 'UK',
                            'United Kingdom', CAST(:confidence AS numeric), 'LOW', 'seeded explanation', 'mock',
                            'test-model', 'triage_v1', :request)
                        RETURNING id
                        """)
                .param("batch", batchId)
                .param("row", row)
                .param("field", field)
                .param("operation", operation)
                .param("confidence", confidence)
                .param("request", UUID.randomUUID())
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
