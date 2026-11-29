package com.pipemend.pipeline.persistence;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Reads quarantine_record for the API (FR-16); QuarantineWriter is the only writer. */
@Repository
public class QuarantineQueryRepository {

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
}
