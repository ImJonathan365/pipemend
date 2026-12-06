package com.pipemend.pipeline.common;

import static org.assertj.core.api.Assertions.assertThat;

import com.pipemend.pipeline.PostgresTestConfiguration;
import java.nio.charset.StandardCharsets;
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
import tools.jackson.databind.node.ObjectNode;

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

    @Test
    void nfr_09_everyActuatorOperationIsDocumentedLikeTheRest() {
        List<String> operations = new ArrayList<>();
        List<String> withoutBody = new ArrayList<>();
        for (Map.Entry<String, JsonNode> path : spec.get("paths").properties()) {
            if (!path.getKey().startsWith("/actuator")) {
                continue;
            }
            for (Map.Entry<String, JsonNode> operation : path.getValue().properties()) {
                String name = operation.getKey() + " " + path.getKey();
                operations.add(name);
                // A response springdoc declares without a body is checked on its own, below; every other one goes
                // through the same assertions as the API.
                ObjectNode withBodies = (ObjectNode) operation.getValue().deepCopy();
                ObjectNode responses = (ObjectNode) withBodies.get("responses");
                for (String code : List.copyOf(responses.propertyNames())) {
                    if (responses.get(code).path("content").isEmpty()) {
                        assertThat(responses.get(code).path("description").asString(""))
                                .as(name + " " + code)
                                .isNotBlank();
                        withoutBody.add(name + " " + code);
                        responses.remove(code);
                    }
                }
                assertDocumented(name, withBodies);
            }
        }

        assertThat(operations)
                .containsExactlyInAnyOrder(
                        "get /actuator",
                        "get /actuator/health",
                        "get /actuator/info",
                        "get /actuator/metrics",
                        "get /actuator/metrics/{requiredMetricName}");
        assertThat(withoutBody).containsExactly("get /actuator/metrics/{requiredMetricName} 404");
        String unknownMeter = http.get()
                .uri("/actuator/metrics/no.such.meter")
                .exchange((request, response) -> response.getStatusCode().value() + ":"
                        + new String(response.getBody().readAllBytes(), StandardCharsets.UTF_8));
        assertThat(unknownMeter).isEqualTo("404:");
        // The examples are shaped like the real answers; jvm.memory.used stands for any meter, because no pipemend.*
        // meter exists before a batch runs.
        Map<String, String> real = Map.of(
                "/actuator", "/actuator",
                "/actuator/info", "/actuator/info",
                "/actuator/metrics", "/actuator/metrics",
                "/actuator/metrics/{requiredMetricName}", "/actuator/metrics/jvm.memory.used");
        real.forEach((path, uri) -> {
            JsonNode answer = JSON.readTree(http.get().uri(uri).retrieve().body(String.class));
            assertThat(examples(spec.get("paths").get(path).at("/get/responses/200")))
                    .as(path)
                    .isNotEmpty()
                    .allSatisfy(example ->
                            assertThat(answer.propertyNames()).as(path).containsAll(example.propertyNames()));
        });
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
