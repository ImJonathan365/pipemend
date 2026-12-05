package com.pipemend.pipeline.triage;

import com.pipemend.pipeline.persistence.AiCallLogRepository;
import com.pipemend.pipeline.persistence.AiCallLogRepository.Outcome;
import com.pipemend.pipeline.triage.contract.TriageJson;
import com.pipemend.pipeline.triage.contract.TriageRequest;
import com.pipemend.pipeline.triage.contract.TriageResponse;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.retry.Retry;
import java.math.BigDecimal;
import java.net.http.HttpClient;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.http.HttpHeaders;
import org.springframework.http.InvalidMediaTypeException;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.cfg.JsonNodeFeature;
import tools.jackson.databind.json.JsonMapper;

/**
 * POST /v1/triage (FR-08) and the docs/06 A.5 table that turns each answer into a {@link TriageOutcome}. Every logical
 * call, also a failed one or one the open circuit breaker refuses, leaves one row in ai_call_log with its attempts
 * (AC-08.5). The circuit breaker wraps the retries, so a logical call counts once in its window (NFR-07). The body of a
 * response never goes to the logs: it carries values of the row.
 */
public final class HttpAiTriageClient implements AiTriagePort {

    static final String TRIAGE_PATH = "/v1/triage";
    static final String REQUEST_ID_HEADER = "X-Request-Id";
    static final String BATCH_ID_HEADER = "X-Batch-Id";
    static final String REQUEST_ID_MDC = "requestId";

    private static final Logger log = LoggerFactory.getLogger(HttpAiTriageClient.class);
    // Without these, 1e-1000000 would read as 0.0 and 1.50 as 1.5, and the numeric limits could not be checked.
    private static final JsonMapper TREE_READER = JsonMapper.builder()
            .enable(JsonNodeFeature.USE_BIG_DECIMAL_FOR_FLOATS)
            .disable(JsonNodeFeature.STRIP_TRAILING_BIGDECIMAL_ZEROES)
            .build();
    // numeric holds 131072 digits before the point and 16383 after, trailing zeros included (postgres:18-alpine).
    static final int NUMERIC_MAX_INTEGER_DIGITS = 131072;
    static final int NUMERIC_MAX_DECIMALS = 16383;
    private static final String HAS_NUL = "has U+0000 in a key or a string";
    private static final String HAS_HUGE_NUMBER = "has a number that PostgreSQL numeric cannot hold";
    // Only these go into a detail or a log line; any other code goes to error_code alone.
    private static final Set<String> KNOWN_CODES = Set.of(
            "INVALID_REQUEST",
            "NOT_FOUND",
            "METHOD_NOT_ALLOWED",
            "VALIDATION_ERROR",
            "RATE_LIMITED",
            "LLM_BUDGET_EXHAUSTED",
            "INTERNAL_ERROR",
            "LLM_INVALID_OUTPUT",
            "LLM_PROVIDER_ERROR",
            "PROVIDER_NOT_CONFIGURED",
            "LLM_TIMEOUT");

    private enum Kind {
        UNAVAILABLE,
        INVALID,
        BUDGET
    }

    private record Received(int status, @Nullable MediaType contentType, String body) {}

    /** One HTTP attempt: an answer of any status, or a transport failure. */
    private sealed interface Attempt {
        boolean retryable();
    }

    private record Answered(Received received) implements Attempt {
        @Override
        public boolean retryable() {
            return AiResilience.retries(received.status(), received.contentType());
        }
    }

    private record Failed(ResourceAccessException error) implements Attempt {
        @Override
        public boolean retryable() {
            return AiResilience.retries(cause(error));
        }
    }

    private final RestClient rest;
    private final JsonMapper json;
    private final AiCallLogRepository callLog;
    private final CircuitBreaker circuit;
    private final Retry retry;

    /** With a circuit breaker of its own, as every test client that builds one. */
    public HttpAiTriageClient(AiClientProperties properties, JsonMapper json, AiCallLogRepository callLog) {
        this(properties, json, callLog, AiResilience.circuitBreaker());
    }

    /** @param json the JsonMapper of Boot, the one the contract tests check the request against */
    public HttpAiTriageClient(
            AiClientProperties properties, JsonMapper json, AiCallLogRepository callLog, CircuitBreaker circuit) {
        HttpClient http = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(properties.connectTimeout())
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(http);
        factory.setReadTimeout(properties.readTimeout());
        this.rest = RestClient.builder()
                .baseUrl(properties.baseUrl().toString())
                .requestFactory(factory)
                .build();
        this.json = json;
        this.callLog = callLog;
        this.circuit = circuit;
        this.retry = Retry.of("ai-service", AiResilience.retryConfig(Attempt::retryable));
    }

    @Override
    public TriageOutcome triage(TriageRequest request) {
        // NFR-08: inside a call, requestId is the id of this AI call, the one sent as X-Request-Id.
        String previous = MDC.get(REQUEST_ID_MDC);
        MDC.put(REQUEST_ID_MDC, request.requestId().toString());
        try {
            return call(request);
        } finally {
            if (previous == null) {
                MDC.remove(REQUEST_ID_MDC);
            } else {
                MDC.put(REQUEST_ID_MDC, previous);
            }
        }
    }

    private TriageOutcome call(TriageRequest request) {
        long start = System.nanoTime();
        if (!circuit.tryAcquirePermission()) {
            // attempts is 1 only because V2 has CHECK (attempts >= 1): no HTTP request was sent (D195).
            save(request, Outcome.CIRCUIT_OPEN, null, null, 1, elapsedMs(start), null, null);
            return new TriageOutcome.Unavailable("the circuit breaker towards ai-service is open");
        }
        TriageOutcome outcome;
        try {
            int[] attempts = {0};
            Attempt last = Retry.decorateSupplier(retry, () -> {
                        attempts[0]++;
                        return attempt(request);
                    })
                    .get();
            outcome = switch (last) {
                case Failed failed -> transportFailure(request, failed.error(), attempts[0], elapsedMs(start));
                case Answered answered
                when answered.received().status() == 200 ->
                    answer(request, answered.received(), attempts[0], elapsedMs(start));
                case Answered answered -> httpFailure(request, answered.received(), attempts[0], elapsedMs(start));
            };
        } catch (RuntimeException e) {
            // Not an answer of ai-service (a failed ai_call_log write, NFR-03): the caller sees it, the breaker does
            // not.
            circuit.releasePermission();
            throw e;
        }
        circuit.onResult(System.nanoTime() - start, TimeUnit.NANOSECONDS, outcome);
        return outcome;
    }

    private Attempt attempt(TriageRequest request) {
        try {
            return new Answered(rest.post()
                    .uri(TRIAGE_PATH)
                    .contentType(MediaType.APPLICATION_JSON)
                    .header(REQUEST_ID_HEADER, request.requestId().toString())
                    .header(BATCH_ID_HEADER, request.batchId().toString())
                    .body(json.writeValueAsBytes(request))
                    .exchange((sent, response) -> new Received(
                            response.getStatusCode().value(),
                            contentType(response.getHeaders()),
                            new String(response.getBody().readAllBytes(), StandardCharsets.UTF_8))));
        } catch (ResourceAccessException e) {
            return new Failed(e);
        }
    }

    private TriageOutcome answer(TriageRequest request, Received received, int attempts, int latencyMs) {
        TriageResponse response;
        try {
            response = TriageJson.parse(received.body());
        } catch (TriageJson.InvalidTriageJsonException e) {
            return invalidAnswer(request, received, attempts, latencyMs, "is not valid against the contract");
        }
        // ai_analysis keeps the whole body, so all of it must fit in jsonb (docs/06 A.5).
        String unstorable;
        try {
            unstorable = unstorable(TREE_READER.readTree(received.body()));
        } catch (NumberFormatException | JacksonException e) {
            // TriageJson took the number as Infinity in an untyped map; BigDecimal cannot hold its exponent at all.
            unstorable = HAS_HUGE_NUMBER;
        }
        if (unstorable != null) {
            return invalidAnswer(request, received, attempts, latencyMs, unstorable);
        }
        // ai_call_log.llm_calls is a smallint; ai-service never makes more than 3 (NFR-07).
        if (response.meta().llmCalls() > Short.MAX_VALUE) {
            return invalidAnswer(request, received, attempts, latencyMs, "has llmCalls out of range");
        }
        return switch (TriageResponseValidator.validate(request, response)) {
            case TriageResponseValidator.Result.Valid valid -> {
                Outcome outcome = response.meta().cacheHit() ? Outcome.CACHE_HIT : Outcome.SUCCESS;
                save(request, outcome, received.status(), null, attempts, latencyMs, null, response.meta());
                yield new TriageOutcome.Analysed(response, received.body(), valid);
            }
            case TriageResponseValidator.Result.Invalid invalid -> {
                log.warn("ai-service answer {} failed the semantic check: {}", request.requestId(), invalid.issues());
                yield invalidAnswer(
                        request, received, attempts, latencyMs, "failed the semantic check " + invalid.issues());
            }
        };
    }

    private TriageOutcome invalidAnswer(
            TriageRequest request, Received received, int attempts, int latencyMs, String why) {
        save(
                request,
                Outcome.INVALID_RESPONSE,
                received.status(),
                null,
                attempts,
                latencyMs,
                nonEmpty(received.body()),
                null);
        return new TriageOutcome.InvalidResponse("The answer of ai-service " + why);
    }

    private TriageOutcome httpFailure(TriageRequest request, Received received, int attempts, int latencyMs) {
        int status = received.status();
        String code = problemCode(received);
        Kind kind;
        Outcome outcome = Outcome.HTTP_ERROR;
        if (status >= 500 && code == null) {
            // A 5xx that is not a problem+json of ai-service comes from the transport (docs/06 A.5).
            kind = Kind.UNAVAILABLE;
            outcome = Outcome.UNAVAILABLE;
        } else if (status >= 500) {
            kind = status == 502 && code.equals("LLM_INVALID_OUTPUT") ? Kind.INVALID : Kind.UNAVAILABLE;
        } else if (status == 429) {
            kind = "LLM_BUDGET_EXHAUSTED".equals(code) ? Kind.BUDGET : Kind.UNAVAILABLE;
        } else {
            // 400, 404, 405, 422 and any other status outside the table: a contract bug, not an outage.
            kind = Kind.INVALID;
        }
        save(request, outcome, status, code, attempts, latencyMs, nonEmpty(received.body()), null);

        String detail =
                "ai-service answered HTTP " + status + (code != null && KNOWN_CODES.contains(code) ? " " + code : "");
        return switch (kind) {
            case UNAVAILABLE -> new TriageOutcome.Unavailable(detail);
            case BUDGET -> new TriageOutcome.BudgetExhausted(detail);
            case INVALID -> {
                if (status < 500) {
                    log.error("ai-service rejected request {}: {}", request.requestId(), detail);
                }
                yield new TriageOutcome.InvalidResponse(detail);
            }
        };
    }

    private TriageOutcome transportFailure(
            TriageRequest request, ResourceAccessException e, int attempts, int latencyMs) {
        Throwable cause = cause(e);
        // HttpConnectTimeoutException is a subclass, so this covers the connect and the read timeout.
        boolean timeout = cause instanceof HttpTimeoutException;
        String type = cause.getClass().getName();
        save(request, timeout ? Outcome.TIMEOUT : Outcome.UNAVAILABLE, null, null, attempts, latencyMs, type, null);
        return new TriageOutcome.Unavailable(
                (timeout ? "ai-service did not answer in time: " : "ai-service is unreachable: ") + type);
    }

    /** @param meta only from an answer that passed the validator */
    private void save(
            TriageRequest request,
            Outcome outcome,
            @Nullable Integer httpStatus,
            @Nullable String errorCode,
            int attempts,
            int latencyMs,
            @Nullable String errorDetail,
            TriageResponse.@Nullable Meta meta) {
        callLog.save(new AiCallLogRepository.Entry(
                request.requestId(),
                request.batchId(),
                request.record().sourceRowNumber(),
                outcome,
                httpStatus,
                errorCode,
                attempts,
                meta == null ? null : meta.llmCalls(),
                latencyMs,
                meta == null ? null : meta.provider(),
                meta == null ? null : meta.model(),
                meta == null ? null : meta.promptVersion(),
                meta == null ? null : meta.inputTokens(),
                meta == null ? null : meta.outputTokens(),
                errorDetail));
    }

    /** The code of a problem+json, or null when the body is not one (docs/06 A.5). */
    private static @Nullable String problemCode(Received received) {
        MediaType type = received.contentType();
        if (type == null || !MediaType.APPLICATION_PROBLEM_JSON.isCompatibleWith(type)) {
            return null;
        }
        try {
            JsonNode code = TREE_READER.readTree(received.body()).get("code");
            return code != null && code.isString() ? code.asString() : null;
        } catch (JacksonException e) {
            return null;
        }
    }

    /** Why PostgreSQL would reject the body in jsonb, or null. Also in the keys TriageJson ignores. */
    private static @Nullable String unstorable(JsonNode node) {
        if (node.isString()) {
            return node.asString().indexOf(0) >= 0 ? HAS_NUL : null;
        }
        if (node.isNumber()) {
            return fitsNumeric(node.decimalValue()) ? null : HAS_HUGE_NUMBER;
        }
        for (Map.Entry<String, JsonNode> property : node.properties()) {
            if (property.getKey().indexOf(0) >= 0) {
                return HAS_NUL;
            }
            String inValue = unstorable(property.getValue());
            if (inValue != null) {
                return inValue;
            }
        }
        if (node.isArray()) {
            for (JsonNode element : node) {
                String inElement = unstorable(element);
                if (inElement != null) {
                    return inElement;
                }
            }
        }
        return null;
    }

    /** In long: the scale of 1e2147483647 is Integer.MIN_VALUE + 1, and precision - scale would overflow an int. */
    private static boolean fitsNumeric(BigDecimal number) {
        long integerDigits = Math.max((long) number.precision() - number.scale(), 0);
        long decimals = Math.max(number.scale(), 0);
        return integerDigits <= NUMERIC_MAX_INTEGER_DIGITS && decimals <= NUMERIC_MAX_DECIMALS;
    }

    private static @Nullable MediaType contentType(HttpHeaders headers) {
        try {
            return headers.getContentType();
        } catch (InvalidMediaTypeException e) {
            return null;
        }
    }

    private static Throwable cause(ResourceAccessException e) {
        return e.getCause() == null ? e : e.getCause();
    }

    private static @Nullable String nonEmpty(String body) {
        return body.isEmpty() ? null : body;
    }

    private static int elapsedMs(long start) {
        return (int) TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);
    }
}
