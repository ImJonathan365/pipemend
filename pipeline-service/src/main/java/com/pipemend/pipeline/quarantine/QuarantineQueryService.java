package com.pipemend.pipeline.quarantine;

import com.pipemend.pipeline.batch.ProcessedRecord.QuarantineReason;
import com.pipemend.pipeline.ingestion.BatchNotFoundException;
import com.pipemend.pipeline.ingestion.InvalidQueryParameterException;
import com.pipemend.pipeline.ingestion.PageResponse;
import com.pipemend.pipeline.persistence.IngestionBatchRepository;
import com.pipemend.pipeline.persistence.QuarantineQueryRepository;
import com.pipemend.pipeline.persistence.QuarantineQueryRepository.Filter;
import com.pipemend.pipeline.persistence.QuarantineQueryRepository.QuarantineView;
import com.pipemend.pipeline.triage.contract.Severity;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Quarantined records for the API (FR-16); quarantine_record is the source of truth. */
@Service
public class QuarantineQueryService {

    private static final String UNCLASSIFIED = "UNCLASSIFIED";
    private static final List<String> SEVERITIES = Stream.concat(
                    Arrays.stream(Severity.values()).map(Enum::name), Stream.of(UNCLASSIFIED))
            .toList();
    private static final List<String> REASONS =
            Arrays.stream(QuarantineReason.values()).map(Enum::name).toList();
    // The CHECK of quarantine_record.status (docs/05 3.3).
    private static final List<String> STATUSES = List.of("PENDING_REVIEW", "RESOLVED", "DISCARDED");

    private final QuarantineQueryRepository records;
    private final IngestionBatchRepository batches;
    private final JsonMapper json;

    public QuarantineQueryService(
            QuarantineQueryRepository records, IngestionBatchRepository batches, JsonMapper json) {
        this.records = records;
        this.batches = batches;
        this.json = json;
    }

    public PageResponse<QuarantineListItem> list(
            @Nullable UUID batchId,
            @Nullable String severity,
            @Nullable String reason,
            @Nullable String status,
            int page,
            int size) {
        check("severity", severity, SEVERITIES);
        check("reason", reason, REASONS);
        check("status", status, STATUSES);
        PageResponse.check(page, size);
        // D292: an unknown batch is a 404, as in docs/06 B.3, not an empty page.
        if (batchId != null && batches.findStatus(batchId).isEmpty()) {
            throw new BatchNotFoundException(batchId);
        }
        boolean unclassified = UNCLASSIFIED.equals(severity);
        Filter filter = new Filter(batchId, unclassified ? null : severity, unclassified, reason, status);
        long total = records.count(filter);
        List<QuarantineListItem> content = records.page(filter, page, size).stream()
                .map(r -> new QuarantineListItem(
                        r.id(),
                        r.batchId(),
                        r.sourceRowNumber(),
                        r.status(),
                        r.quarantineReason(),
                        r.maxSeverity(),
                        r.summary(),
                        r.createdAt()))
                .toList();
        return PageResponse.of(content, page, size, total);
    }

    // D291: case-sensitive, as the status filter of the batch list.
    private static void check(String name, @Nullable String value, List<String> allowed) {
        if (value != null && !allowed.contains(value)) {
            throw new InvalidQueryParameterException("The parameter '" + name + "' must be one of " + allowed + ".");
        }
    }

    public QuarantineDetail find(long id) {
        return records.find(id).map(this::detail).orElseThrow(() -> new QuarantineNotFoundException(id));
    }

    private QuarantineDetail detail(QuarantineView record) {
        return new QuarantineDetail(
                record.id(),
                record.batchId(),
                record.sourceRowNumber(),
                record.status(),
                record.quarantineReason(),
                record.maxSeverity(),
                record.summary(),
                json.readTree(record.rawPayloadJson()),
                json.readTree(record.violationsJson()),
                tree(record.aiAnalysisJson()),
                tree(record.policyDecisionJson()),
                record.createdAt());
    }

    private @Nullable JsonNode tree(@Nullable String value) {
        return value == null ? null : json.readTree(value);
    }
}
