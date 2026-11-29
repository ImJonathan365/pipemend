package com.pipemend.pipeline.metrics;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.Map;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** GET /api/v1/metrics/summary as docs/06 B.3 describes it. */
public record MetricsSummary(
        Scope scope,
        Batches batches,
        Records records,
        Ai ai,
        Map<String, Long> quarantineBySeverity,
        Map<String, Long> quarantineByReason,
        long corrections,
        Map<String, Long> correctionsByOperation,
        Map<String, Long> correctionsByField) {

    public record Scope(
            @Nullable UUID batchId,
            @Nullable OffsetDateTime from,
            @Nullable OffsetDateTime to) {}

    public record Batches(long total, long completed, long failed, long rejected, long running) {}

    public record Records(
            long read,
            long loadedDirect,
            long autoCorrected,
            long quarantined,
            BigDecimal directRate,
            BigDecimal autoCorrectionRate,
            BigDecimal quarantineRate) {}

    public record Ai(
            long calls,
            long cacheHits,
            long failures,
            @Nullable Long avgLatencyMs,
            @Nullable Long p95LatencyMs,
            long inputTokens,
            long outputTokens,
            long llmCalls) {}
}
