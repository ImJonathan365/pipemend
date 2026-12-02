package com.pipemend.pipeline.corrections;

import com.pipemend.pipeline.ingestion.BatchNotFoundException;
import com.pipemend.pipeline.ingestion.InvalidQueryParameterException;
import com.pipemend.pipeline.ingestion.PageResponse;
import com.pipemend.pipeline.persistence.CorrectionQueryRepository;
import com.pipemend.pipeline.persistence.CorrectionQueryRepository.CorrectionView;
import com.pipemend.pipeline.persistence.CorrectionQueryRepository.Filter;
import com.pipemend.pipeline.persistence.IngestionBatchRepository;
import com.pipemend.pipeline.schema.FieldSpec;
import com.pipemend.pipeline.schema.SchemaDefinition;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import tools.jackson.databind.json.JsonMapper;

/** Automatic corrections for the API (FR-16); correction_log is the source of truth. */
@Service
public class CorrectionQueryService {

    private static final Set<String> OPERATIONS =
            Set.of("TRIM", "NORMALIZE_CASE", "PARSE_DATE", "PARSE_NUMBER", "MAP_TO_ENUM", "NULLIFY_TOKEN");

    private final CorrectionQueryRepository corrections;
    private final IngestionBatchRepository batches;
    private final JsonMapper json;
    private final Set<String> fields;

    public CorrectionQueryService(
            CorrectionQueryRepository corrections,
            IngestionBatchRepository batches,
            JsonMapper json,
            SchemaDefinition schema) {
        this.corrections = corrections;
        this.batches = batches;
        this.json = json;
        // The canonical fields of the loaded schema, never a list written by hand (D291).
        this.fields =
                new TreeSet<>(schema.fields().stream().map(FieldSpec::name).toList());
    }

    public PageResponse<CorrectionResponse> list(
            @Nullable UUID batchId, @Nullable String field, @Nullable String operation, int page, int size) {
        if (field != null && !fields.contains(field)) {
            throw new InvalidQueryParameterException("The parameter 'field' must be one of " + fields + ".");
        }
        if (operation != null && !OPERATIONS.contains(operation)) {
            throw new InvalidQueryParameterException(
                    "The parameter 'operation' must be one of " + new TreeSet<>(OPERATIONS) + ".");
        }
        PageResponse.check(page, size);
        // D292: an unknown batch is a 404, as in docs/06 B.3, not an empty page.
        if (batchId != null && batches.findStatus(batchId).isEmpty()) {
            throw new BatchNotFoundException(batchId);
        }
        Filter filter = new Filter(batchId, field, operation);
        long total = corrections.count(filter);
        List<CorrectionResponse> content = corrections.page(filter, page, size).stream()
                .map(this::response)
                .toList();
        return PageResponse.of(content, page, size, total);
    }

    private CorrectionResponse response(CorrectionView c) {
        return new CorrectionResponse(
                c.id(),
                c.batchId(),
                c.sourceRowNumber(),
                c.salesTransactionId(),
                c.field(),
                c.errorCode(),
                c.operation(),
                c.operationParamsJson() == null ? null : json.readTree(c.operationParamsJson()),
                c.originalValue(),
                c.correctedValue(),
                // D295: 0.970 is written as 0.97, 1.000 as 1 and 0.000 as 0.
                c.confidence().stripTrailingZeros(),
                c.severity(),
                c.aiExplanation(),
                new CorrectionResponse.Ai(c.aiProvider(), c.aiModel(), c.promptVersion(), c.aiRequestId()),
                c.appliedAt());
    }
}
