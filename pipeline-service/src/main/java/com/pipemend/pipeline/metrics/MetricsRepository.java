package com.pipemend.pipeline.metrics;

import com.pipemend.pipeline.persistence.AiCallLogRepository;
import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** The aggregates of docs/06 B.3, always from the tables (AC-15.4). */
@Repository
public class MetricsRepository {

    // docs/06 B.3: the batches of the scope, and the ones whose rows count (AC-15.2, AC-15.3). Without batchId only
    // COMPLETED batches count, so a FAILED or RUNNING batch never breaks read = direct + autoCorrected + quarantined.
    private static final String SCOPE = """
            WITH scope AS (
                SELECT id, status, read_count FROM ingestion_batch
                WHERE (CAST(:batchId AS uuid) IS NULL OR id = :batchId)
                    AND (CAST(:from AS timestamptz) IS NULL OR received_at >= :from)
                    AND (CAST(:to AS timestamptz) IS NULL OR received_at < :to)
            ), counted AS (
                SELECT id, read_count FROM scope WHERE CAST(:batchId AS uuid) IS NOT NULL OR status = 'COMPLETED'
            )
            """;

    // docs/06 B.3: the latency of the calls that reached ai-service and were not answered from its cache.
    private static final String TIMED = "outcome NOT IN ('CACHE_HIT', 'CIRCUIT_OPEN')";

    private final JdbcClient jdbc;

    public MetricsRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public record Filter(
            @Nullable UUID batchId,
            @Nullable OffsetDateTime from,
            @Nullable OffsetDateTime to) {}

    public record RecordCounts(long read, long direct, long autoCorrected) {}

    public record AiAggregates(
            long calls,
            long cacheHits,
            long failures,
            @Nullable Double avgLatencyMs,
            @Nullable Double p95LatencyMs,
            long inputTokens,
            long outputTokens,
            long llmCalls) {}

    public MetricsSummary.Batches batches(Filter filter) {
        return query(filter, """
                        SELECT count(*) AS total,
                            count(*) FILTER (WHERE status = 'COMPLETED') AS completed,
                            count(*) FILTER (WHERE status = 'FAILED') AS failed,
                            count(*) FILTER (WHERE status = 'REJECTED') AS rejected,
                            count(*) FILTER (WHERE status IN ('RUNNING', 'RECEIVED')) AS running
                        FROM scope
                        """)
                .query((rs, row) -> new MetricsSummary.Batches(
                        rs.getLong("total"),
                        rs.getLong("completed"),
                        rs.getLong("failed"),
                        rs.getLong("rejected"),
                        rs.getLong("running")))
                .single();
    }

    public RecordCounts records(Filter filter) {
        return query(filter, """
                        SELECT (SELECT coalesce(sum(read_count), 0) FROM counted) AS read,
                            count(*) FILTER (WHERE load_origin = 'DIRECT') AS direct,
                            count(*) FILTER (WHERE load_origin = 'AUTO_CORRECTED') AS auto_corrected
                        FROM sales_transaction WHERE batch_id IN (SELECT id FROM counted)
                        """)
                .query((rs, row) ->
                        new RecordCounts(rs.getLong("read"), rs.getLong("direct"), rs.getLong("auto_corrected")))
                .single();
    }

    public AiAggregates ai(Filter filter) {
        return query(filter, """
                        SELECT count(*) FILTER (WHERE %s) AS calls,
                            count(*) FILTER (WHERE outcome = 'CACHE_HIT') AS cache_hits,
                            count(*) FILTER (WHERE outcome NOT IN ('SUCCESS', 'CACHE_HIT')) AS failures,
                            CAST(avg(latency_ms) FILTER (WHERE %s) AS float8) AS avg_latency,
                            percentile_cont(0.95) WITHIN GROUP (ORDER BY latency_ms) FILTER (WHERE %s) AS p95_latency,
                            coalesce(sum(input_tokens), 0) AS input_tokens,
                            coalesce(sum(output_tokens), 0) AS output_tokens,
                            coalesce(sum(llm_calls), 0) AS llm_calls
                        FROM ai_call_log WHERE batch_id IN (SELECT id FROM counted)
                        """.formatted(AiCallLogRepository.SPENDS_BUDGET, TIMED, TIMED))
                .query((rs, row) -> new AiAggregates(
                        rs.getLong("calls"),
                        rs.getLong("cache_hits"),
                        rs.getLong("failures"),
                        rs.getObject("avg_latency", Double.class),
                        rs.getObject("p95_latency", Double.class),
                        rs.getLong("input_tokens"),
                        rs.getLong("output_tokens"),
                        rs.getLong("llm_calls")))
                .single();
    }

    public Map<String, Long> quarantineBySeverity(Filter filter) {
        return grouped(filter, "coalesce(max_severity, 'UNCLASSIFIED')", "quarantine_record");
    }

    public Map<String, Long> quarantineByReason(Filter filter) {
        return grouped(filter, "quarantine_reason", "quarantine_record");
    }

    public Map<String, Long> correctionsByOperation(Filter filter) {
        return grouped(filter, "operation", "correction_log");
    }

    public Map<String, Long> correctionsByField(Filter filter) {
        return grouped(filter, "field_name", "correction_log");
    }

    private Map<String, Long> grouped(Filter filter, String key, String table) {
        Map<String, Long> counts = new HashMap<>();
        query(
                        filter,
                        "SELECT %s AS k, count(*) AS n FROM %s WHERE batch_id IN (SELECT id FROM counted) GROUP BY 1"
                                .formatted(key, table))
                .query((rs, row) -> counts.put(rs.getString("k"), rs.getLong("n")))
                .list();
        return counts;
    }

    private JdbcClient.StatementSpec query(Filter filter, String select) {
        return jdbc.sql(SCOPE + select)
                .param("batchId", filter.batchId())
                .param("from", filter.from())
                .param("to", filter.to());
    }
}
