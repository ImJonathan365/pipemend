package com.pipemend.pipeline.common;

import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.responses.ApiResponse;
import java.util.Map;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * /actuator/health is an endpoint of docs/06 part B, so it gets a description and examples like the rest (AC-18.3,
 * D282). /actuator/info and /actuator/metrics keep the generic documentation of springdoc.
 */
@Configuration(proxyBeanMethods = false)
public class OpenApiConfiguration {

    static final String HEALTH_PATH = "/actuator/health";

    private static final String UP = """
            {"status": "UP", "groups": ["liveness", "readiness"],
             "components": {"db": {"status": "UP", "details": {"database": "PostgreSQL",
              "validationQuery": "isValid()"}}, "diskSpace": {"status": "UP"}, "livenessState": {"status": "UP"},
              "ping": {"status": "UP"}, "readinessState": {"status": "UP"}}}
            """;
    private static final String DOWN = """
            {"status": "DOWN", "groups": ["liveness", "readiness"],
             "components": {"db": {"status": "DOWN", "details": {"error": "Unable to acquire a connection"}},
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
            get.setDescription("Liveness of the pipeline with the state of PostgreSQL and the disk (NFR-09). Any"
                    + " component DOWN makes the whole status DOWN and the answer a 503.");
            ApiResponse ok = get.getResponses().get("200");
            ok.setDescription("UP: every component is up");
            ok.setContent(
                    withExample(ok.getContent(), json.readValue(UP, new TypeReference<Map<String, Object>>() {})));
            get.getResponses()
                    .addApiResponse(
                            "503",
                            new ApiResponse()
                                    .description("DOWN: at least one component is down")
                                    .content(withExample(
                                            ok.getContent(),
                                            json.readValue(DOWN, new TypeReference<Map<String, Object>>() {}))));
        };
    }

    /** The same media types springdoc declares for the actuator, each with the example. */
    private static Content withExample(Content declared, Map<String, Object> example) {
        Content content = new Content();
        declared.forEach((type, media) -> content.addMediaType(
                type, new MediaType().schema(media.getSchema()).example(example)));
        return content;
    }
}
