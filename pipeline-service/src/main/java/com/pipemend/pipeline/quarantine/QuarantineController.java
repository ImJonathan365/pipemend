package com.pipemend.pipeline.quarantine;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/quarantine")
public class QuarantineController {

    private final QuarantineQueryService quarantine;

    public QuarantineController(QuarantineQueryService quarantine) {
        this.quarantine = quarantine;
    }

    @Operation(
            summary = "A quarantined record with its AI analysis",
            description = "The raw record, its violations, the AI analysis and the policy decision as stored (FR-16,"
                    + " AC-16.2). aiAnalysis and maxSeverity are null when the record has no AI analysis.")
    @ApiResponse(
            responseCode = "200",
            description = "The quarantined record",
            content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE, examples = @ExampleObject(value = """
                                {"id": 912, "batchId": "8a2e6d1c-43b2-4f55-8f6b-1f2b3c4d5e6f",
                                 "sourceRowNumber": 377, "status": "PENDING_REVIEW",
                                 "quarantineReason": "AI_REVIEW_REQUIRED", "maxSeverity": "CRITICAL",
                                 "summary": "La factura C536391 es una cancelación, pero la cantidad es positiva.",
                                 "rawPayload": {"Invoice": "C536391", "StockCode": "22556", "Quantity": "24"},
                                 "violations": [{"violationId": "v1", "field": "_record",
                                  "errorCode": "BUSINESS_RULE_VIOLATION", "receivedValue": "24"}],
                                 "aiAnalysis": {"recordDecision": "NEEDS_HUMAN_REVIEW", "maxSeverity": "CRITICAL",
                                  "meta": {"provider": "mock", "model": "mock-rules-v1",
                                   "promptVersion": "triage_v1"}},
                                 "policyDecision": null, "createdAt": "2026-10-05T14:03:15Z"}
                                """)))
    @ApiResponse(
            responseCode = "400",
            description = "INVALID_PARAMETER: the id is not a number",
            content =
                    @Content(
                            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            examples = @ExampleObject(value = """
                                {"type": "https://pipemend.dev/problems/invalid-parameter",
                                 "title": "Invalid parameter", "status": 400,
                                 "detail": "The parameter 'id' has an invalid value.",
                                 "instance": "/api/v1/quarantine/abc", "code": "INVALID_PARAMETER",
                                 "requestId": "5f1c2b3a-0d4e-4f6a-9b8c-7d6e5f4a3b2c"}
                                """)))
    @ApiResponse(
            responseCode = "404",
            description = "QUARANTINE_NOT_FOUND",
            content =
                    @Content(
                            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            examples = @ExampleObject(value = """
                                {"type": "https://pipemend.dev/problems/quarantine-not-found",
                                 "title": "Quarantined record not found", "status": 404,
                                 "detail": "No quarantined record with id 912.",
                                 "instance": "/api/v1/quarantine/912", "code": "QUARANTINE_NOT_FOUND",
                                 "requestId": "5f1c2b3a-0d4e-4f6a-9b8c-7d6e5f4a3b2c"}
                                """)))
    @GetMapping("/{id}")
    public QuarantineDetail record(@PathVariable long id) {
        return quarantine.find(id);
    }
}
