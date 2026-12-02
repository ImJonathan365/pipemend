package com.pipemend.pipeline.metrics;

import com.pipemend.pipeline.batch.ProcessedRecord.QuarantineReason;
import com.pipemend.pipeline.ingestion.BatchNotFoundException;
import com.pipemend.pipeline.ingestion.InvalidQueryParameterException;
import com.pipemend.pipeline.metrics.MetricsRepository.AiAggregates;
import com.pipemend.pipeline.metrics.MetricsRepository.Filter;
import com.pipemend.pipeline.metrics.MetricsRepository.RecordCounts;
import com.pipemend.pipeline.persistence.IngestionBatchRepository;
import com.pipemend.pipeline.schema.FieldSpec;
import com.pipemend.pipeline.schema.SchemaDefinition;
import com.pipemend.pipeline.triage.contract.Operation;
import com.pipemend.pipeline.triage.contract.Severity;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.OffsetDateTime;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/** FR-15. */
@Service
public class MetricsService {

    private static final List<String> SEVERITIES = Stream.concat(
                    Arrays.stream(Severity.values()).map(Enum::name), Stream.of("UNCLASSIFIED"))
            .toList();
    private static final List<String> REASONS =
            Arrays.stream(QuarantineReason.values()).map(Enum::name).toList();
    private static final List<String> OPERATIONS =
            Arrays.stream(Operation.values()).map(Enum::name).toList();

    private final MetricsRepository metrics;
    private final IngestionBatchRepository batches;
    private final List<String> fields;

    public MetricsService(MetricsRepository metrics, IngestionBatchRepository batches, SchemaDefinition schema) {
        this.metrics = metrics;
        this.batches = batches;
        this.fields = schema.fields().stream().map(FieldSpec::name).toList();
    }

    // D273: one snapshot, so the sums of docs/06 B.3 agree within a response even while a batch commits chunks.
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public MetricsSummary summary(@Nullable UUID batchId, @Nullable OffsetDateTime from, @Nullable OffsetDateTime to) {
        if (from != null && to != null && !from.isBefore(to)) {
            throw new InvalidQueryParameterException("The parameter 'from' must be earlier than 'to'.");
        }
        if (batchId != null && batches.findStatus(batchId).isEmpty()) {
            throw new BatchNotFoundException(batchId);
        }
        Filter filter = new Filter(batchId, from, to);
        RecordCounts records = metrics.records(filter);
        Map<String, Long> bySeverity = complete(SEVERITIES, metrics.quarantineBySeverity(filter));
        long quarantined = sum(bySeverity);
        Map<String, Long> byOperation = complete(OPERATIONS, metrics.correctionsByOperation(filter));
        AiAggregates ai = metrics.ai(filter);
        return new MetricsSummary(
                new MetricsSummary.Scope(batchId, from, to),
                metrics.batches(filter),
                new MetricsSummary.Records(
                        records.read(),
                        records.direct(),
                        records.autoCorrected(),
                        quarantined,
                        rate(records.direct(), records.read()),
                        rate(records.autoCorrected(), records.read()),
                        rate(quarantined, records.read())),
                new MetricsSummary.Ai(
                        ai.calls(),
                        ai.cacheHits(),
                        ai.failures(),
                        milliseconds(ai.avgLatencyMs()),
                        milliseconds(ai.p95LatencyMs()),
                        ai.inputTokens(),
                        ai.outputTokens(),
                        ai.llmCalls()),
                bySeverity,
                complete(REASONS, metrics.quarantineByReason(filter)),
                sum(byOperation),
                byOperation,
                complete(fields, metrics.correctionsByField(filter)));
    }

    /** docs/06 B.3: every key, in the order of its catalogue, with 0 when nothing has it. */
    private static Map<String, Long> complete(List<String> keys, Map<String, Long> counts) {
        Map<String, Long> all = new LinkedHashMap<>();
        keys.forEach(key -> all.put(key, counts.getOrDefault(key, 0L)));
        return all;
    }

    private static long sum(Map<String, Long> counts) {
        return counts.values().stream().mapToLong(Long::longValue).sum();
    }

    /** Four decimals (docs/06 B.3); 0 when nothing was read. */
    private static BigDecimal rate(long part, long read) {
        if (read == 0) {
            return BigDecimal.ZERO.setScale(4);
        }
        return BigDecimal.valueOf(part).divide(BigDecimal.valueOf(read), 4, RoundingMode.HALF_UP);
    }

    private static @Nullable Long milliseconds(@Nullable Double value) {
        return value == null ? null : Math.round(value);
    }
}
