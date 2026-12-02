package com.pipemend.pipeline.common;

import static org.assertj.core.api.Assertions.assertThat;

import com.pipemend.pipeline.PostgresTestConfiguration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * FR-18 over real HTTP: Swagger UI and the spec are served (AC-18.1), and every endpoint of docs/06 part B has a
 * description and an example per response (AC-18.3, D283). Later branches cannot add an endpoint without them.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(PostgresTestConfiguration.class)
class OpenApiDocumentationTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    @LocalServerPort
    int port;

    private RestClient http;
    private JsonNode spec;

    @BeforeEach
    void setUp() {
        http = RestClient.create("http://localhost:" + port);
        spec = JSON.readTree(http.get().uri("/v3/api-docs").retrieve().body(String.class));
    }

    @Test
    void ac_18_1_swaggerUiIsServed() {
        int status = http.get()
                .uri("/swagger-ui.html")
                .exchange((request, response) -> response.getStatusCode().value());
        String page = http.get().uri("/swagger-ui/index.html").retrieve().body(String.class);

        assertThat(status).isIn(200, 302);
        assertThat(page).contains("swagger-ui");
    }

    @Test
    void ac_18_3_everyOperationOfTheApiHasADescriptionAndAnExamplePerResponse() {
        List<String> operations = new ArrayList<>();
        for (Map.Entry<String, JsonNode> path : spec.get("paths").properties()) {
            if (!path.getKey().startsWith("/api/v1/")) {
                continue;
            }
            for (Map.Entry<String, JsonNode> operation : path.getValue().properties()) {
                String name = operation.getKey() + " " + path.getKey();
                operations.add(name);
                assertDocumented(name, operation.getValue());
            }
        }

        assertThat(operations)
                .contains(
                        "post /api/v1/ingestions",
                        "get /api/v1/ingestions",
                        "get /api/v1/ingestions/{batchId}",
                        "get /api/v1/ingestions/samples",
                        "post /api/v1/ingestions/samples/{sampleName}",
                        "get /api/v1/metrics/summary",
                        "get /api/v1/quarantine",
                        "get /api/v1/quarantine/{id}",
                        "get /api/v1/corrections");
    }

    @Test
    void d282_theActuatorHealthOfPartBIsDocumentedLikeTheRest() {
        JsonNode health = spec.at("/paths/~1actuator~1health/get");

        assertDocumented("get /actuator/health", health);
        assertThat(examples(health.at("/responses/200")))
                .allSatisfy(
                        example -> assertThat(example.get("status").asString()).isEqualTo("UP"));
        // D287: the AI component, up, and down while the pipeline stays UP.
        assertThat(examples(health.at("/responses/200")))
                .extracting(
                        example -> example.at("/components/aiService/status").asString(""))
                .containsOnly("UP", "UNKNOWN")
                .contains("UP", "UNKNOWN");
        assertThat(examples(health.at("/responses/503")))
                .allSatisfy(
                        example -> assertThat(example.get("status").asString()).isEqualTo("DOWN"));
    }

    private static void assertDocumented(String name, JsonNode operation) {
        assertThat(operation.path("summary").asString("")).as(name).isNotBlank();
        assertThat(operation.path("description").asString("")).as(name).isNotBlank();
        JsonNode responses = operation.path("responses");
        assertThat(responses.size()).as(name).isPositive();
        for (Map.Entry<String, JsonNode> response : responses.properties()) {
            String label = name + " " + response.getKey();
            assertThat(response.getValue().path("description").asString(""))
                    .as(label)
                    .isNotBlank();
            assertThat(response.getValue().path("content").propertyNames())
                    .as(label)
                    .doesNotContain("*/*");
            // A malformed example text would arrive as a string; each one must be a JSON object, or a non-empty
            // array of objects for a list answered as an array (the samples listing of FR-03).
            assertThat(examples(response.getValue()))
                    .as(label)
                    .isNotEmpty()
                    .allSatisfy(example -> assertThat(isObjectOrArrayOfObjects(example))
                            .as(label)
                            .isTrue());
        }
    }

    private static boolean isObjectOrArrayOfObjects(JsonNode example) {
        if (example.isObject()) {
            return true;
        }
        if (!example.isArray() || example.isEmpty()) {
            return false;
        }
        for (JsonNode element : example) {
            if (!element.isObject()) {
                return false;
            }
        }
        return true;
    }

    private static List<JsonNode> examples(JsonNode response) {
        List<JsonNode> found = new ArrayList<>();
        for (JsonNode media : response.path("content")) {
            if (media.has("example")) {
                found.add(media.get("example"));
            }
            for (JsonNode example : media.path("examples")) {
                found.add(example.get("value"));
            }
        }
        return found;
    }
}
