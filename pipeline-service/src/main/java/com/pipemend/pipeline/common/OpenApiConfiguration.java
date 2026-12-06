package com.pipemend.pipeline.common;

import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.Paths;
import io.swagger.v3.oas.models.examples.Example;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.responses.ApiResponse;
import java.util.Map;
import java.util.TreeMap;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * /actuator/health is an endpoint of docs/06 part B, so it gets a description and examples like the rest (AC-18.3,
 * D282), aiService included (D287). The other actuator endpoints of NFR-09 that springdoc shows get the same (D406),
 * with examples shaped like their real answers.
 */
@Configuration(proxyBeanMethods = false)
public class OpenApiConfiguration {

    static final String HEALTH_PATH = "/actuator/health";

    private static final String UP = """
            {"status": "UP", "groups": ["liveness", "readiness"],
             "components": {"aiService": {"status": "UP", "details": {"status": "ok", "provider": "mock"}},
              "db": {"status": "UP", "details": {"database": "PostgreSQL", "validationQuery": "isValid()"}},
              "diskSpace": {"status": "UP"}, "livenessState": {"status": "UP"}, "ping": {"status": "UP"},
              "readinessState": {"status": "UP"}}}
            """;
    // D287: the AI down leaves the pipeline UP, so this is still a 200.
    private static final String UP_WITHOUT_AI = """
            {"status": "UP", "groups": ["liveness", "readiness"],
             "components": {"aiService": {"status": "UNKNOWN",
               "details": {"reason": "ai-service did not answer /health"}},
              "db": {"status": "UP", "details": {"database": "PostgreSQL", "validationQuery": "isValid()"}},
              "diskSpace": {"status": "UP"}, "livenessState": {"status": "UP"}, "ping": {"status": "UP"},
              "readinessState": {"status": "UP"}}}
            """;
    private static final String DOWN = """
            {"status": "DOWN", "groups": ["liveness", "readiness"],
             "components": {"aiService": {"status": "UP", "details": {"status": "ok", "provider": "mock"}},
              "db": {"status": "DOWN", "details": {"error": "Unable to acquire a connection"}},
              "diskSpace": {"status": "UP"}, "livenessState": {"status": "UP"}, "ping": {"status": "UP"},
              "readinessState": {"status": "UP"}}}
            """;

    @Bean
    OpenApiCustomizer actuatorHealthDocumentation() {
        JsonMapper json = JsonMapper.builder().build();
        return openApi -> {
            PathItem health =
                    openApi.getPaths() == null ? null : openApi.getPaths().get(HEALTH_PATH);
            if (health == null || health.getGet() == null) {
                return;
            }
            Operation get = health.getGet();
            get.setDescription("Liveness of the pipeline with the state of PostgreSQL, the disk and ai-service"
                    + " (NFR-09). A component DOWN makes the whole status DOWN and the answer a 503; ai-service never"
                    + " reports DOWN, only UNKNOWN, because the pipeline keeps working without it.");
            ApiResponse ok = get.getResponses().get("200");
            Content declared = ok.getContent();
            ok.setDescription("UP: PostgreSQL and the disk are up, whatever the state of ai-service");
            ok.setContent(withExamples(
                    declared,
                    Map.of(
                            "up",
                            new Example().summary("Everything up").value(parse(json, UP)),
                            "upWithoutAi",
                            new Example().summary("ai-service down: still UP").value(parse(json, UP_WITHOUT_AI)))));
            get.getResponses()
                    .addApiResponse(
                            "503",
                            new ApiResponse()
                                    .description("DOWN: PostgreSQL or the disk is down")
                                    .content(withExamples(
                                            declared,
                                            Map.of(
                                                    "down",
                                                    new Example()
                                                            .summary("PostgreSQL down")
                                                            .value(parse(json, DOWN))))));
        };
    }

    private static final String LINKS = """
            {"_links": {"self": {"href": "http://localhost:8080/actuator", "templated": false},
              "info": {"href": "http://localhost:8080/actuator/info", "templated": false},
              "health": {"href": "http://localhost:8080/actuator/health", "templated": false},
              "health-path": {"href": "http://localhost:8080/actuator/health/{*path}", "templated": true},
              "metrics": {"href": "http://localhost:8080/actuator/metrics", "templated": false},
              "metrics-requiredMetricName": {"href": "http://localhost:8080/actuator/metrics/{requiredMetricName}",
                "templated": true}}}
            """;
    // No info contributor is configured, so the endpoint answers an empty object.
    private static final String INFO = "{}";
    private static final String NAMES = """
            {"names": ["hikaricp.connections.active", "http.server.requests", "jvm.memory.used",
              "pipemend.ai.triage.latency", "pipemend.batch.duration", "pipemend.quarantine",
              "pipemend.records.processed"]}
            """;
    private static final String METRIC = """
            {"name": "pipemend.records.processed",
             "measurements": [{"statistic": "COUNT", "value": 1000.0}],
             "availableTags": [{"tag": "outcome", "values": ["auto_corrected", "direct", "quarantined"]}]}
            """;

    @Bean
    OpenApiCustomizer actuatorEndpointsDocumentation() {
        JsonMapper json = JsonMapper.builder().build();
        return openApi -> {
            document(
                    openApi.getPaths(),
                    "/actuator",
                    "Links to the actuator endpoints this service exposes (NFR-09).",
                    "The links, by endpoint id",
                    new Example().summary("Exposed endpoints").value(parse(json, LINKS)));
            document(
                    openApi.getPaths(),
                    "/actuator/info",
                    "Build and application information (NFR-09). No contributor is configured, so it is empty.",
                    "The information, empty in this service",
                    new Example().summary("No contributor").value(parse(json, INFO)));
            document(
                    openApi.getPaths(),
                    "/actuator/metrics",
                    "Names of the Micrometer meters (NFR-09). The pipemend.* meters appear once a batch has run.",
                    "The meter names",
                    new Example().summary("After a batch").value(parse(json, NAMES)));
            Operation metric = document(
                    openApi.getPaths(),
                    "/actuator/metrics/{requiredMetricName}",
                    "Measurements and tags of one meter (NFR-09), such as pipemend.records.processed by outcome.",
                    "The meter",
                    new Example().summary("Records processed after dirty-1k").value(parse(json, METRIC)));
            if (metric != null && metric.getResponses().get("404") != null) {
                metric.getResponses().get("404").setDescription("No meter with that name; the body is empty");
            }
        };
    }

    /** Description of the operation and of its 200, with the example; null when springdoc did not publish it. */
    private static Operation document(
            Paths paths, String path, String description, String okDescription, Example example) {
        PathItem item = paths == null ? null : paths.get(path);
        if (item == null || item.getGet() == null) {
            return null;
        }
        Operation get = item.getGet();
        get.setDescription(description);
        ApiResponse ok = get.getResponses().get("200");
        ok.setDescription(okDescription);
        ok.setContent(withExamples(ok.getContent(), Map.of("example", example)));
        return get;
    }

    private static Map<String, Object> parse(JsonMapper json, String example) {
        return json.readValue(example, new TypeReference<Map<String, Object>>() {});
    }

    /** The same media types springdoc declares for the actuator, each with the examples. */
    private static Content withExamples(Content declared, Map<String, Example> examples) {
        Content content = new Content();
        declared.forEach((type, media) -> content.addMediaType(
                type, new MediaType().schema(media.getSchema()).examples(new TreeMap<>(examples))));
        return content;
    }
}
