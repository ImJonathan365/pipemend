package com.pipemend.pipeline.corrections;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.options;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.awaitility.Awaitility.await;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.pipemend.pipeline.PostgresTestConfiguration;
import com.pipemend.pipeline.persistence.AiCallLogRepository;
import com.pipemend.pipeline.triage.AiClientProperties;
import com.pipemend.pipeline.triage.AiTriagePort;
import com.pipemend.pipeline.triage.HttpAiTriageClient;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * GET /api/v1/corrections after the real job, whose AI is WireMock on 127.0.0.1 with one fixed answer: TRIM of both
 * fields of the one invalid row. The policy, verifiers and revalidation are the real ones.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({PostgresTestConfiguration.class, CorrectionsJobTest.WireMockClient.class})
class CorrectionsJobTest {

    private static final WireMockServer SERVER =
            new WireMockServer(options().bindAddress("127.0.0.1").dynamicPort());

    // The request id is the only part of the answer taken from the request.
    private static final String ANSWER = """
            {"requestId": "{{jsonPath request.body '$.requestId'}}", "recordDecision": "AUTO_FIXABLE",
             "maxSeverity": "LOW", "summary": "Outer spaces.",
             "analyses": [
              {"violationId": "v1", "field": "invoice_no", "rootCause": "WHITESPACE", "explanation": "Leading space.",
               "severity": "LOW", "classification": "AUTO_FIXABLE", "confidence": 0.99,
               "correction": {"operation": "TRIM", "originalValue": " 536365", "proposedValue": "536365",
                "parameters": {}}, "suggestedHumanAction": null},
              {"violationId": "v2", "field": "country", "rootCause": "WHITESPACE", "explanation": "Outer spaces.",
               "severity": "LOW", "classification": "AUTO_FIXABLE", "confidence": 0.98,
               "correction": {"operation": "TRIM", "originalValue": "  United Kingdom ",
                "proposedValue": "United Kingdom", "parameters": {}}, "suggestedHumanAction": null}],
             "meta": {"provider": "mock", "model": "test-model", "promptVersion": "triage_v1", "latencyMs": 1,
              "cacheHit": false, "inputTokens": null, "outputTokens": null, "llmCalls": 0}}
            """;

    static {
        SERVER.start();
        SERVER.stubFor(post(urlEqualTo("/v1/triage"))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody(ANSWER)
                        .withTransformers("response-template")));
    }

    @LocalServerPort
    int port;

    @Autowired
    JdbcClient jdbc;

    @Autowired
    JsonMapper json;

    @AfterAll
    static void stopServer() {
        SERVER.stop();
    }

    @Test
    void ac_16_3_theCorrectionsOfARealBatchAreListedAsTheJobWroteThem() {
        RestClient http = RestClient.create("http://localhost:" + port);
        String csv = "Invoice,StockCode,Description,Quantity,InvoiceDate,Price,Customer ID,Country\n"
                + "536365,85123A,ITEM " + UUID.randomUUID() + ",6,2010-12-01 08:26:00,2.55,17850,United Kingdom\n"
                + "\" 536365\",85123A,ITEM,6,2010-12-01 08:26:00,2.55,17850,\"  United Kingdom \"\n";
        UUID batchId = upload(http, csv);
        await().atMost(Duration.ofMinutes(1)).until(() -> "COMPLETED".equals(status(batchId)));
        long saleId = jdbc.sql("SELECT id FROM sales_transaction WHERE batch_id = :b AND source_row_number = 2")
                .param("b", batchId)
                .query(Long.class)
                .single();
        String request = jdbc.sql("SELECT request_id FROM ai_call_log WHERE batch_id = :b")
                .param("b", batchId)
                .query(String.class)
                .single();

        Map<String, Object> page = json.readValue(
                http.get()
                        .uri("/api/v1/corrections?batchId=" + batchId)
                        .retrieve()
                        .body(String.class),
                new TypeReference<Map<String, Object>>() {});

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> content = (List<Map<String, Object>>) page.get("content");
        assertThat(page).containsEntry("totalElements", 2);
        assertThat(content).extracting(e -> ((Number) e.get("id")).longValue()).isSorted();
        assertThat(content)
                .extracting(e -> e.get("field"), e -> e.get("originalValue"), e -> e.get("correctedValue"))
                .containsExactlyInAnyOrder(
                        tuple("invoice_no", " 536365", "536365"),
                        tuple("country", "  United Kingdom ", "United Kingdom"));
        assertThat(content)
                .allSatisfy(e -> assertThat(e)
                        .containsEntry("batchId", batchId.toString())
                        .containsEntry("sourceRowNumber", 2)
                        .containsEntry("salesTransactionId", (int) saleId)
                        .containsEntry("operation", "TRIM")
                        .containsEntry("severity", "LOW")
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
                                        request)));
        assertThat(content)
                .extracting(e -> e.get("confidence"), e -> e.get("aiExplanation"))
                .containsExactlyInAnyOrder(tuple(0.99, "Leading space."), tuple(0.98, "Outer spaces."));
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
                return "corrections.csv";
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

    @TestConfiguration
    static class WireMockClient {

        @Bean
        @Primary
        AiTriagePort wireMockTriage(AiClientProperties defaults, JsonMapper json, AiCallLogRepository callLog) {
            return new HttpAiTriageClient(
                    new AiClientProperties(
                            URI.create(SERVER.baseUrl()), defaults.connectTimeout(), defaults.readTimeout()),
                    json,
                    callLog);
        }
    }
}
