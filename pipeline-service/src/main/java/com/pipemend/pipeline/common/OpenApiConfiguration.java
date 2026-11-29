package com.pipemend.pipeline.common;

import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.PathItem;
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
 * D282), aiService included (D287). /actuator/info and /actuator/metrics keep the generic documentation of springdoc.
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
