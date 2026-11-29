package com.pipemend.pipeline.quarantine;

import com.pipemend.pipeline.persistence.QuarantineQueryRepository;
import com.pipemend.pipeline.persistence.QuarantineQueryRepository.QuarantineView;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Quarantined records for the API (FR-16); quarantine_record is the source of truth. */
@Service
public class QuarantineQueryService {

    private final QuarantineQueryRepository records;
    private final JsonMapper json;

    public QuarantineQueryService(QuarantineQueryRepository records, JsonMapper json) {
        this.records = records;
        this.json = json;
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
