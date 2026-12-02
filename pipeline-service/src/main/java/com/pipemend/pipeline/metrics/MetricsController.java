package com.pipemend.pipeline.metrics;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/metrics")
public class MetricsController {

    private final MetricsService metrics;

    public MetricsController(MetricsService metrics) {
        this.metrics = metrics;
    }

    @Operation(
            summary = "Pipeline metrics",
            description = "Computed from the tables (FR-15). Without batchId only COMPLETED batches count for records,"
                    + " quarantine, corrections and AI; the batches block counts every status.")
    @ApiResponse(
            responseCode = "200",
            description = "The metrics of the scope",
            content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE, examples = @ExampleObject(value = """
                                {"scope": {"batchId": null, "from": null, "to": null},
                                 "batches": {"total": 6, "completed": 5, "failed": 0, "rejected": 1, "running": 0},
                                 "records": {"read": 12000, "loadedDirect": 11412, "autoCorrected": 380,
                                  "quarantined": 208, "directRate": 0.9510, "autoCorrectionRate": 0.0317,
                                  "quarantineRate": 0.0173},
                                 "ai": {"calls": 187, "cacheHits": 423, "failures": 2, "avgLatencyMs": 912,
                                  "p95LatencyMs": 2140, "inputTokens": 145230, "outputTokens": 38012,
                                  "llmCalls": 195},
                                 "quarantineBySeverity": {"LOW": 3, "MEDIUM": 41, "HIGH": 117, "CRITICAL": 44,
                                  "UNCLASSIFIED": 3},
                                 "quarantineByReason": {"AI_REVIEW_REQUIRED": 180, "POLICY_REJECTED": 22,
                                  "VERIFICATION_FAILED": 3, "REVALIDATION_FAILED": 0, "AI_UNAVAILABLE": 3,
                                  "AI_INVALID_RESPONSE": 0, "AI_BUDGET_EXCEEDED": 0, "PROCESSING_ERROR": 0},
                                 "corrections": 402,
                                 "correctionsByOperation": {"TRIM": 120, "NORMALIZE_CASE": 40, "PARSE_DATE": 88,
                                  "PARSE_NUMBER": 101, "MAP_TO_ENUM": 39, "NULLIFY_TOKEN": 14},
                                 "correctionsByField": {"invoice_no": 30, "stock_code": 60, "description": 0,
                                  "quantity": 0, "invoice_date": 88, "unit_price": 70, "customer_id": 45,
                                  "country": 109}}
                                """)))
    @ApiResponse(
            responseCode = "400",
            description = "INVALID_PARAMETER: batchId is not a UUID, from or to is not ISO-8601, or from is not"
                    + " earlier than to",
            content =
                    @Content(
                            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            examples = @ExampleObject(value = """
                                {"type": "https://pipemend.dev/problems/invalid-parameter",
                                 "title": "Invalid parameter", "status": 400,
                                 "detail": "The parameter 'from' must be earlier than 'to'.",
                                 "instance": "/api/v1/metrics/summary", "code": "INVALID_PARAMETER",
                                 "requestId": "5f1c2b3a-0d4e-4f6a-9b8c-7d6e5f4a3b2c"}
                                """)))
    @ApiResponse(
            responseCode = "404",
            description = "BATCH_NOT_FOUND: no batch with that batchId",
            content =
                    @Content(
                            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            examples = @ExampleObject(value = """
                                {"type": "https://pipemend.dev/problems/batch-not-found", "title": "Batch not found",
                                 "status": 404,
                                 "detail": "No batch with id 8a2e6d1c-43b2-4f55-8f6b-1f2b3c4d5e6f.",
                                 "instance": "/api/v1/metrics/summary", "code": "BATCH_NOT_FOUND",
                                 "requestId": "5f1c2b3a-0d4e-4f6a-9b8c-7d6e5f4a3b2c"}
                                """)))
    @GetMapping("/summary")
    public MetricsSummary summary(
            @Parameter(description = "One batch, in any status") @RequestParam(required = false) @Nullable UUID batchId,
            @Parameter(description = "Batches received at or after this instant (ISO-8601)")
                    @RequestParam(required = false)
                    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
                    @Nullable
                    OffsetDateTime from,
            @Parameter(description = "Batches received before this instant (ISO-8601)")
                    @RequestParam(required = false)
                    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
                    @Nullable
                    OffsetDateTime to) {
        return metrics.summary(batchId, from, to);
    }
}
