package com.pipemend.pipeline.persistence;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Reads quarantine_record for the API (FR-16); QuarantineWriter is the only writer. */
@Repository
public class QuarantineQueryRepository {

    // Every filter is optional and they combine with AND; unclassified means no AI analysis (AC-15.6).
    private static final String WHERE = """
            WHERE (CAST(:batchId AS uuid) IS NULL OR q.batch_id = :batchId)
                AND (CAST(:severity AS text) IS NULL OR q.max_severity = :severity)
                AND (NOT :unclassified OR q.max_severity IS NULL)
                AND (CAST(:reason AS text) IS NULL OR q.quarantine_reason = :reason)
                AND (CAST(:status AS text) IS NULL OR q.status = :status)
            """;

    private final JdbcClient jdbc;

    public QuarantineQueryRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<QuarantineView> find(long id) {
        return jdbc.sql("""
                        SELECT id, batch_id, source_row_number, status, quarantine_reason, max_severity, summary,
                            raw_payload, violations, ai_analysis, policy_decision, created_at
                        FROM quarantine_record WHERE id = :id
                        """)
                .param("id", id)
                .query(QuarantineQueryRepository::view)
                .optional();
    }

    /** By id ascending (D290), without rawPayload or aiAnalysis. */
    public List<QuarantineItemView> page(Filter filter, int page, int size) {
        return jdbc.sql("""
                        SELECT q.id, q.batch_id, q.source_row_number, q.status, q.quarantine_reason, q.max_severity,
                            q.summary, q.created_at
                        FROM quarantine_record q
                        """ + WHERE + "ORDER BY q.id LIMIT :size OFFSET :offset")
                .params(filter.params())
                .param("size", size)
                .param("offset", (long) page * size)
                .query((rs, row) -> new QuarantineItemView(
                        rs.getLong("id"),
                        rs.getObject("batch_id", UUID.class),
                        rs.getInt("source_row_number"),
                        rs.getString("status"),
                        rs.getString("quarantine_reason"),
                        rs.getString("max_severity"),
                        rs.getString("summary"),
                        rs.getObject("created_at", OffsetDateTime.class)))
                .list();
    }

    public long count(Filter filter) {
        return jdbc.sql("SELECT count(*) FROM quarantine_record q " + WHERE)
                .params(filter.params())
                .query(Long.class)
                .single();
    }

    private static QuarantineView view(ResultSet rs, int row) throws SQLException {
        return new QuarantineView(
                rs.getLong("id"),
                rs.getObject("batch_id", UUID.class),
                rs.getInt("source_row_number"),
                rs.getString("status"),
                rs.getString("quarantine_reason"),
                rs.getString("max_severity"),
                rs.getString("summary"),
                rs.getString("raw_payload"),
                rs.getString("violations"),
                rs.getString("ai_analysis"),
                rs.getString("policy_decision"),
                rs.getObject("created_at", OffsetDateTime.class));
    }

    /** The jsonb columns stay as text; the API returns them as stored (D294). */
    public record QuarantineView(
            long id,
            UUID batchId,
            int sourceRowNumber,
            String status,
            String quarantineReason,
            @Nullable String maxSeverity,
            String summary,
            String rawPayloadJson,
            String violationsJson,
            @Nullable String aiAnalysisJson,
            @Nullable String policyDecisionJson,
            OffsetDateTime createdAt) {}

    /** @param severity a value of max_severity, never UNCLASSIFIED; that one is {@code unclassified} */
    public record Filter(
            @Nullable UUID batchId,
            @Nullable String severity,
            boolean unclassified,
            @Nullable String reason,
            @Nullable String status) {

        private Map<String, @Nullable Object> params() {
            Map<String, @Nullable Object> params = new HashMap<>();
            params.put("batchId", batchId);
            params.put("severity", severity);
            params.put("unclassified", unclassified);
            params.put("reason", reason);
            params.put("status", status);
            return params;
        }
    }

    public record QuarantineItemView(
            long id,
            UUID batchId,
            int sourceRowNumber,
            String status,
            String quarantineReason,
            @Nullable String maxSeverity,
            String summary,
            OffsetDateTime createdAt) {}
}
