package com.pipemend.pipeline.triage;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.options;
import static org.assertj.core.api.Assertions.assertThat;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.pipemend.pipeline.PostgresTestConfiguration;
import java.net.URI;
import java.time.Duration;
import java.util.Map;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.Status;
import tools.jackson.databind.json.JsonMapper;

/** D287: UP only when ai-service says ok; UNKNOWN otherwise, never DOWN, and no body in the details. WireMock on 127.0.0.1. */
class AiServiceHealthIndicatorTest {

    private static final WireMockServer SERVER =
            new WireMockServer(options().bindAddress("127.0.0.1").dynamicPort());

    @BeforeAll
    static void start() {
        SERVER.start();
    }

    @AfterAll
    static void stop() {
        SERVER.stop();
    }

    private static Health health(int status, String body) {
        SERVER.resetAll();
        SERVER.stubFor(get(urlEqualTo("/health"))
                .willReturn(aResponse()
                        .withStatus(status)
                        .withHeader("Content-Type", "application/json")
                        .withBody(body)));
        return indicator(URI.create(SERVER.baseUrl())).health();
    }

    private static AiServiceHealthIndicator indicator(URI baseUrl) {
        return new AiServiceHealthIndicator(
                new AiClientProperties(baseUrl, Duration.ofSeconds(1), Duration.ofSeconds(30)),
                JsonMapper.builder().build());
    }

    @Test
    void d287_okIsUpWithItsProvider() {
        Health health = health(200, "{\"status\":\"ok\",\"provider\":\"mock\",\"providerConfigured\":true}");

        assertThat(health.getStatus()).isEqualTo(Status.UP);
        assertThat(health.getDetails()).isEqualTo(Map.of("status", "ok", "provider", "mock"));
    }

    @Test
    void d287_degradedIsUnknownNeverDown() {
        Health health =
                health(200, "{\"status\":\"degraded\",\"provider\":\"anthropic\",\"providerConfigured\":false}");

        assertThat(health.getStatus()).isEqualTo(Status.UNKNOWN);
        assertThat(health.getDetails()).isEqualTo(Map.of("status", "degraded", "provider", "anthropic"));
    }

    @Test
    void d287_anErrorAnswerIsUnknownAndItsBodyIsNotRepeated() {
        Health health = health(500, "{\"detail\":\"sentinel-of-the-body\"}");

        assertThat(health.getStatus()).isEqualTo(Status.UNKNOWN);
        assertThat(health.getDetails()).isEqualTo(Map.of("reason", "ai-service did not answer /health"));
    }

    @Test
    void d287_anUnexpectedStatusIsNotEchoed() {
        Health health = health(200, "{\"status\":\"sentinel-of-the-body\"}");

        assertThat(health.getStatus()).isEqualTo(Status.UNKNOWN);
        assertThat(health.getDetails()).isEqualTo(Map.of("status", "unexpected answer"));
    }

    @Test
    void d287_anUnreachableServiceIsUnknown() {
        Health health = indicator(URI.create(PostgresTestConfiguration.AI_DOWN)).health();

        assertThat(health.getStatus()).isEqualTo(Status.UNKNOWN);
        assertThat(health.getDetails()).isEqualTo(Map.of("reason", "ai-service did not answer /health"));
    }

    // NFR-09: an empty answer is no answer, with or without a content type; spaces count as empty.
    @ParameterizedTest(name = "body \"{0}\", Content-Type {1}")
    @CsvSource(value = {"'', true", "'', false", "'   ', true"})
    void nfr_09_anEmpty200IsUnknownLikeNoAnswer(String body, boolean withContentType) {
        SERVER.resetAll();
        var response = aResponse().withStatus(200).withBody(body);
        SERVER.stubFor(get(urlEqualTo("/health"))
                .willReturn(withContentType ? response.withHeader("Content-Type", "application/json") : response));

        Health health = indicator(URI.create(SERVER.baseUrl())).health();

        assertThat(health.getStatus()).isEqualTo(Status.UNKNOWN);
        assertThat(health.getDetails()).isEqualTo(Map.of("reason", "ai-service did not answer /health"));
    }

    @Test
    void nfr_09_aBodyThatIsNotJsonIsUnknown() {
        Health health = health(200, "not json");

        assertThat(health.getStatus()).isEqualTo(Status.UNKNOWN);
        assertThat(health.getDetails()).isEqualTo(Map.of("reason", "ai-service did not answer /health"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"[]", "\"ok\"", "42", "null"})
    void nfr_09_jsonThatIsNotAnObjectIsUnknownAndNotEchoed(String body) {
        Health health = health(200, body);

        assertThat(health.getStatus()).isEqualTo(Status.UNKNOWN);
        assertThat(health.getDetails()).isEqualTo(Map.of("status", "unexpected answer"));
    }
}
