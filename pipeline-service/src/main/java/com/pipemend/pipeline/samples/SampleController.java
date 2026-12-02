package com.pipemend.pipeline.samples;

import com.pipemend.pipeline.ingestion.IngestionResponse;
import com.pipemend.pipeline.ingestion.IngestionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import java.io.IOException;
import java.net.URI;
import java.util.List;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/ingestions/samples")
public class SampleController {

    private final SampleCatalog samples;
    private final IngestionService ingestions;

    public SampleController(SampleCatalog samples, IngestionService ingestions) {
        this.samples = samples;
        this.ingestions = ingestions;
    }

    @Operation(
            summary = "Samples packaged in the image",
            description = "The files under /app/samples that can be ingested by name, sorted by name (FR-03).")
    @ApiResponse(
            responseCode = "200",
            description = "The samples",
            content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE, examples = @ExampleObject(value = """
                                [{"name": "clean-1k.csv", "sourceType": "CSV", "sizeBytes": 87484},
                                 {"name": "dirty-1k.csv", "sourceType": "CSV", "sizeBytes": 87413}]
                                """)))
    @GetMapping
    public List<SampleResponse> list() {
        return samples.list().stream()
                .map(sample -> new SampleResponse(sample.name(), "CSV", sample.sizeBytes()))
                .toList();
    }

    @Operation(
            summary = "Ingest a packaged sample",
            description = "Exactly as uploading that file (AC-03.1): the same 202, and a 409 DUPLICATE_INGESTION with"
                    + " existingBatchId if it was already ingested (AC-03.4).")
    @ApiResponse(
            responseCode = "202",
            description = "Batch registered; follow it at the Location header",
            content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE, examples = @ExampleObject(value = """
                                {"batchId": "8a2e6d1c-43b2-4f55-8f6b-1f2b3c4d5e6f", "status": "RUNNING",
                                 "sourceFilename": "clean-1k.csv", "sourceType": "CSV",
                                 "sourceChecksum": "3f9a...c01", "receivedAt": "2026-10-05T14:03:11Z"}
                                """)))
    @ApiResponse(
            responseCode = "404",
            description = "SAMPLE_NOT_FOUND: the name is not in the listing",
            content =
                    @Content(
                            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            examples = @ExampleObject(value = """
                                {"type": "https://pipemend.dev/problems/sample-not-found", "title": "Sample not found",
                                 "status": 404, "detail": "No sample named 'dirty-2k.csv'.",
                                 "instance": "/api/v1/ingestions/samples/dirty-2k.csv", "code": "SAMPLE_NOT_FOUND",
                                 "requestId": "5f1c2b3a-0d4e-4f6a-9b8c-7d6e5f4a3b2c"}
                                """)))
    @ApiResponse(
            responseCode = "409",
            description = "DUPLICATE_INGESTION: the sample was already ingested",
            content =
                    @Content(
                            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            examples = @ExampleObject(value = """
                                {"type": "https://pipemend.dev/problems/duplicate-ingestion",
                                 "title": "Duplicate ingestion", "status": 409,
                                 "detail": "A file with the same content was already ingested.",
                                 "instance": "/api/v1/ingestions/samples/clean-1k.csv",
                                 "code": "DUPLICATE_INGESTION", "requestId": "5f1c2b3a-0d4e-4f6a-9b8c-7d6e5f4a3b2c",
                                 "existingBatchId": "8a2e6d1c-43b2-4f55-8f6b-1f2b3c4d5e6f",
                                 "existingStatus": "COMPLETED"}
                                """)))
    @PostMapping("/{sampleName}")
    public ResponseEntity<IngestionResponse> ingest(@PathVariable String sampleName) throws IOException {
        SampleCatalog.Sample sample =
                samples.find(sampleName).orElseThrow(() -> new SampleNotFoundException(sampleName));
        IngestionResponse response = ingestions.ingest(sample.name(), new FileSystemResource(sample.path()));
        return ResponseEntity.accepted()
                .location(URI.create("/api/v1/ingestions/" + response.batchId()))
                .body(response);
    }
}
