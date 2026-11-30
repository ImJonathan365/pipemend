package com.pipemend.pipeline.quarantine;

import java.time.OffsetDateTime;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** An element of GET /api/v1/quarantine (AC-16.1, D290): the detail of B.4 without its jsonb columns. */
public record QuarantineListItem(
        long id,
        UUID batchId,
        int sourceRowNumber,
        String status,
        String quarantineReason,
        @Nullable String maxSeverity,
        String summary,
        OffsetDateTime createdAt) {}
