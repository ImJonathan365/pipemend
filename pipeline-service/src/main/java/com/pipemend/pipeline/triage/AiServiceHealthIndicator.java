package com.pipemend.pipeline.triage;

import java.net.http.HttpClient;
import java.time.Duration;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * The aiService component of /actuator/health (NFR-09). It asks ai-service only when health is requested, so it never
 * blocks startup, and it never reports DOWN (D287): the pipeline keeps working without the AI (AI_UNAVAILABLE), so an
 * AI outage must not make the pipeline unhealthy. UNKNOWN has the lowest priority, so the overall status stays UP.
 */
// The bean name, aiServiceHealthIndicator, gives the health component its name: aiService.
@Component
public class AiServiceHealthIndicator implements HealthIndicator {

    // Both well under the 3 s timeout of the compose healthcheck (docker-compose.yml).
    private static final Duration TIMEOUT = Duration.ofSeconds(1);

    private final RestClient rest;
    private final JsonMapper json;

    public AiServiceHealthIndicator(AiClientProperties properties, JsonMapper json) {
        HttpClient http = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(TIMEOUT)
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(http);
        factory.setReadTimeout(TIMEOUT);
        this.rest = RestClient.builder()
                .baseUrl(properties.baseUrl().toString())
                .requestFactory(factory)
                .build();
        this.json = json;
    }

    @Override
    public Health health() {
        JsonNode body;
        try {
            String text = rest.get().uri("/health").retrieve().body(String.class);
            // NFR-09: an empty 200 is no answer; parsing a null body would throw outside this catch.
            if (text == null || text.isBlank()) {
                return noAnswer();
            }
            body = json.readTree(text);
        } catch (RestClientException | JacksonException e) {
            return noAnswer();
        }
        String status = body.path("status").asString("");
        Health.Builder health = "ok".equals(status) ? Health.up() : Health.unknown();
        // docs/06 A.3 has only ok and degraded; anything else is not echoed.
        health.withDetail("status", "ok".equals(status) || "degraded".equals(status) ? status : "unexpected answer");
        if (body.path("provider").isString()) {
            health.withDetail("provider", body.get("provider").asString());
        }
        return health.build();
    }

    /** A short reason only: no exception message and no body reach the health details. */
    private static Health noAnswer() {
        return Health.unknown()
                .withDetail("reason", "ai-service did not answer /health")
                .build();
    }
}
