package com.pipemend.pipeline.common;

import static org.assertj.core.api.Assertions.assertThat;

import com.pipemend.pipeline.PostgresTestConfiguration;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.web.client.RestClient;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * P8 of the Sprint 6 plan (D287): with ai-service down, as in every test here, /actuator/health is still a 200 with
 * status UP, which is what `curl -fsS` of the compose healthcheck needs to keep the pipeline healthy.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(PostgresTestConfiguration.class)
class ActuatorHealthTest {

    @LocalServerPort
    int port;

    @Autowired
    JsonMapper json;

    @Test
    @SuppressWarnings("unchecked")
    void p8_withTheAiDownTheHealthStaysUpAndTheAiIsUnknown() {
        record Reply(int status, Map<String, Object> body) {}
        Reply reply = RestClient.create("http://localhost:" + port)
                .get()
                .uri("/actuator/health")
                .exchange((request, response) -> new Reply(
                        response.getStatusCode().value(),
                        json.readValue(
                                response.getBody().readAllBytes(), new TypeReference<Map<String, Object>>() {})));

        assertThat(reply.status()).isEqualTo(200);
        assertThat(reply.body()).containsEntry("status", "UP");
        Map<String, Object> ai =
                (Map<String, Object>) ((Map<String, Object>) reply.body().get("components")).get("aiService");
        assertThat(ai)
                .isEqualTo(
                        Map.of("status", "UNKNOWN", "details", Map.of("reason", "ai-service did not answer /health")));
    }
}
