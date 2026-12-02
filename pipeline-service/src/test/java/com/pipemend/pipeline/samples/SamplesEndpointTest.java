package com.pipemend.pipeline.samples;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.pipemend.pipeline.PostgresTestConfiguration;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.json.JsonMapper;

/** FR-03 over real HTTP, with small files in the temporary samples directory of the context (AC-03.1 to AC-03.4). */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(PostgresTestConfiguration.class)
class SamplesEndpointTest {

    private static final String HEADER =
            "Invoice,StockCode,Description,Quantity,InvoiceDate,Price,Customer ID,Country\n";

    private static final String ITEM = "ITEM " + UUID.randomUUID();

    @Value("${pipemend.samples-dir}")
    Path samples;

    @LocalServerPort
    int port;

    @Autowired
    JdbcClient jdbc;

    @Autowired
    JsonMapper json;

    @Test
    void d300_theListingHasTheCsvSamplesByNameWithoutGroundTruth() throws IOException {
        Reply reply = get("/api/v1/ingestions/samples");

        assertThat(reply.status()).isEqualTo(200);
        assertThat(json.readValue(reply.body(), List.class))
                .containsExactly(
                        Map.of("name", "clean.csv", "sourceType", "CSV", "sizeBytes", size("clean.csv")),
                        Map.of("name", "second.csv", "sourceType", "CSV", "sizeBytes", size("second.csv")));
    }

    @Test
    void ac_03_1_and_ac_03_4_aSampleIsIngestedAsAnUploadAndTwiceIsADuplicate() {
        Reply first = post("/api/v1/ingestions/samples/clean.csv");

        assertThat(first.status()).isEqualTo(202);
        Map<String, Object> created = map(first);
        UUID batchId = UUID.fromString((String) created.get("batchId"));
        assertThat(first.location()).isEqualTo("/api/v1/ingestions/" + batchId);
        assertThat(created).containsEntry("sourceFilename", "clean.csv").containsEntry("sourceType", "CSV");
        await().atMost(Duration.ofMinutes(1)).until(() -> "COMPLETED".equals(column(batchId, "status")));
        assertThat(column(batchId, "read_count")).isEqualTo(2);
        assertThat(column(batchId, "direct_count")).isEqualTo(2);

        Reply second = post("/api/v1/ingestions/samples/clean.csv");

        assertThat(second.status()).isEqualTo(409);
        assertThat(map(second))
                .containsEntry("code", "DUPLICATE_INGESTION")
                .containsEntry("existingBatchId", batchId.toString());
    }

    @Test
    void ac_03_2_aNameOutsideTheListingIsNotFound() {
        // The ground truth file exists in the directory but is not a sample (D299, D301).
        for (String name : List.of("missing.csv", "CLEAN.csv", "clean.labels.csv", "notes.txt")) {
            Reply reply = post("/api/v1/ingestions/samples/" + name);

            assertThat(reply.status()).as(name).isEqualTo(404);
            assertThat(reply.contentType()).as(name).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
            assertThat(map(reply))
                    .as(name)
                    .containsEntry("code", "SAMPLE_NOT_FOUND")
                    .containsEntry("detail", "No sample named '" + name + "'.");
            assertThat((String) map(reply).get("requestId")).as(name).isNotBlank();
        }
    }

    @BeforeEach
    void writeSamples() throws IOException {
        Files.writeString(
                samples.resolve("clean.csv"),
                HEADER
                        + "536365,85123A," + ITEM + ",6,2010-12-01 08:26:00,2.55,17850,United Kingdom\n"
                        + "536366,85123A," + ITEM + ",2,2010-12-01 08:28:00,2.55,17850,United Kingdom\n");
        Files.writeString(
                samples.resolve("second.csv"),
                HEADER + "536367,85123A," + ITEM + " B,3,2010-12-01 08:30:00,2.55,17850,United Kingdom\n");
        Files.writeString(samples.resolve("clean.labels.csv"), "source_row_number,field,error_type\n");
        Files.writeString(samples.resolve("notes.txt"), "not a sample\n");
        Files.createDirectories(samples.resolve("nested.csv"));
    }

    private int size(String name) throws IOException {
        return (int) Files.size(samples.resolve(name));
    }

    private Object column(UUID batchId, String column) {
        return jdbc.sql("SELECT " + column + " FROM ingestion_batch WHERE id = :id")
                .param("id", batchId)
                .query()
                .singleValue();
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> map(Reply reply) {
        return json.readValue(reply.body(), Map.class);
    }

    private Reply get(String uri) {
        return http().get().uri(uri).exchange((request, response) -> reply(response));
    }

    private Reply post(String uri) {
        return http().post().uri(uri).exchange((request, response) -> reply(response));
    }

    private RestClient http() {
        return RestClient.create("http://localhost:" + port);
    }

    private static Reply reply(RestClient.RequestHeadersSpec.ConvertibleClientHttpResponse response)
            throws IOException {
        return new Reply(
                response.getStatusCode().value(),
                String.valueOf(response.getHeaders().getContentType()),
                String.valueOf(response.getHeaders().getLocation()),
                new String(response.getBody().readAllBytes(), StandardCharsets.UTF_8));
    }

    private record Reply(int status, String contentType, String location, String body) {}
}
