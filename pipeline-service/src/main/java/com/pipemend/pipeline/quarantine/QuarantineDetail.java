package com.pipemend.pipeline.quarantine;

import java.time.OffsetDateTime;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import tools.jackson.databind.JsonNode;

/** A quarantined record as docs/06 B.4 describes it (AC-16.2). */
public record QuarantineDetail(
        long id,
        UUID batchId,
        int sourceRowNumber,
        String status,
        String quarantineReason,
        @Nullable String maxSeverity,
        String summary,
        JsonNode rawPayload,
        JsonNode violations,
        @Nullable JsonNode aiAnalysis,
        @Nullable JsonNode policyDecision,
        OffsetDateTime createdAt) {}
