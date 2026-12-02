package com.pipemend.pipeline.corrections;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import tools.jackson.databind.JsonNode;

/** An automatic correction as docs/06 B.5 describes it (AC-16.3). */
public record CorrectionResponse(
        long id,
        UUID batchId,
        int sourceRowNumber,
        long salesTransactionId,
        String field,
        String errorCode,
        String operation,
        @Nullable JsonNode operationParams,
        @Nullable String originalValue,
        @Nullable String correctedValue,
        BigDecimal confidence,
        String severity,
        String aiExplanation,
        Ai ai,
        OffsetDateTime appliedAt) {

    public record Ai(String provider, String model, String promptVersion, UUID requestId) {}
}
