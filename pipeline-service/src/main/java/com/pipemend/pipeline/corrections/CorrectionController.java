package com.pipemend.pipeline.corrections;

import com.pipemend.pipeline.ingestion.PageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/corrections")
public class CorrectionController {

    private final CorrectionQueryService corrections;

    public CorrectionController(CorrectionQueryService corrections) {
        this.corrections = corrections;
    }

    @Operation(
            summary = "Automatic corrections, oldest first",
            description = "One element per corrected field, from batches in any status, ordered by id (FR-16,"
                    + " AC-16.3). The filters are optional and combine with AND.")
    @ApiResponse(
            responseCode = "200",
            description = "A page of corrections",
            content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE, examples = @ExampleObject(value = """
                                {"content": [{"id": 55, "batchId": "8a2e6d1c-43b2-4f55-8f6b-1f2b3c4d5e6f",
                                  "sourceRowNumber": 152, "salesTransactionId": 10452, "field": "invoice_date",
                                  "errorCode": "INVALID_FORMAT", "operation": "PARSE_DATE",
                                  "operationParams": {"sourcePattern": "dd/MM/yyyy HH:mm"},
                                  "originalValue": "25/12/2010 08:26", "correctedValue": "2010-12-25 08:26:00",
                                  "confidence": 0.97, "severity": "LOW",
                                  "aiExplanation": "La fecha viene en formato día/mes/año.",
                                  "ai": {"provider": "mock", "model": "mock-rules-v1", "promptVersion": "triage_v1",
                                   "requestId": "0b6c3f5e-7f0f-4a55-9d0e-2a1f0f1b6a10"},
                                  "appliedAt": "2026-10-05T14:03:14Z"}],
                                 "page": 0, "size": 20, "totalElements": 1, "totalPages": 1}
                                """)))
    @ApiResponse(
            responseCode = "400",
            description = "INVALID_PARAMETER: batchId is not a UUID, field is not a canonical field, operation is"
                    + " unknown, page below 0 or size outside 1..200",
            content =
                    @Content(
                            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            examples = @ExampleObject(value = """
                                {"type": "https://pipemend.dev/problems/invalid-parameter",
                                 "title": "Invalid parameter", "status": 400,
                                 "detail": "The parameter 'operation' must be one of [MAP_TO_ENUM, NORMALIZE_CASE,\
                                 NULLIFY_TOKEN, PARSE_DATE, PARSE_NUMBER, TRIM].",
                                 "instance": "/api/v1/corrections", "code": "INVALID_PARAMETER",
                                 "requestId": "5f1c2b3a-0d4e-4f6a-9b8c-7d6e5f4a3b2c"}
                                """)))
    @ApiResponse(
            responseCode = "404",
            description = "BATCH_NOT_FOUND: batchId names no batch",
            content =
                    @Content(
                            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            examples = @ExampleObject(value = """
                                {"type": "https://pipemend.dev/problems/batch-not-found", "title": "Batch not found",
                                 "status": 404,
                                 "detail": "No batch with id 8a2e6d1c-43b2-4f55-8f6b-1f2b3c4d5e6f.",
                                 "instance": "/api/v1/corrections", "code": "BATCH_NOT_FOUND",
                                 "requestId": "5f1c2b3a-0d4e-4f6a-9b8c-7d6e5f4a3b2c"}
                                """)))
    @GetMapping
    public PageResponse<CorrectionResponse> corrections(
            @RequestParam(required = false) @Nullable UUID batchId,
            @RequestParam(required = false) @Nullable String field,
            @RequestParam(required = false) @Nullable String operation,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return corrections.list(batchId, field, operation, page, size);
    }
}
