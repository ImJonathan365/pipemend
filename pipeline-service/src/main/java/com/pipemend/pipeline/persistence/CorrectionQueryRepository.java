package com.pipemend.pipeline.persistence;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Reads correction_log for the API (FR-16); CorrectionLogWriter is the only writer. */
@Repository
public class CorrectionQueryRepository {

    // Every filter is optional and they combine with AND.
    private static final String WHERE = """
            WHERE (CAST(:batchId AS uuid) IS NULL OR c.batch_id = :batchId)
                AND (CAST(:field AS text) IS NULL OR c.field_name = :field)
                AND (CAST(:operation AS text) IS NULL OR c.operation = :operation)
            """;

    private final JdbcClient jdbc;

    public CorrectionQueryRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** By id ascending (D290). salesTransactionId comes from a JOIN on (batch_id, source_row_number), docs/05 3.4. */
    public List<CorrectionView> page(Filter filter, int page, int size) {
        return jdbc.sql("""
                        SELECT c.id, c.batch_id, c.source_row_number, s.id AS sales_transaction_id, c.field_name,
                            c.error_code, c.operation, c.operation_params, c.original_value, c.corrected_value,
                            c.confidence, c.severity, c.ai_explanation, c.ai_provider, c.ai_model, c.prompt_version,
                            c.ai_request_id, c.applied_at
                        FROM correction_log c
                        JOIN sales_transaction s
                            ON s.batch_id = c.batch_id AND s.source_row_number = c.source_row_number
                        """ + WHERE + "ORDER BY c.id LIMIT :size OFFSET :offset")
                .params(filter.params())
                .param("size", size)
                .param("offset", (long) page * size)
                .query(CorrectionQueryRepository::view)
                .list();
    }

    public long count(Filter filter) {
        return jdbc.sql("SELECT count(*) FROM correction_log c " + WHERE)
                .params(filter.params())
                .query(Long.class)
                .single();
    }

    private static CorrectionView view(ResultSet rs, int row) throws SQLException {
        return new CorrectionView(
                rs.getLong("id"),
                rs.getObject("batch_id", UUID.class),
                rs.getInt("source_row_number"),
                rs.getLong("sales_transaction_id"),
                rs.getString("field_name"),
                rs.getString("error_code"),
                rs.getString("operation"),
                rs.getString("operation_params"),
                rs.getString("original_value"),
                rs.getString("corrected_value"),
                rs.getBigDecimal("confidence"),
                rs.getString("severity"),
                rs.getString("ai_explanation"),
                rs.getString("ai_provider"),
                rs.getString("ai_model"),
                rs.getString("prompt_version"),
                rs.getObject("ai_request_id", UUID.class),
                rs.getObject("applied_at", OffsetDateTime.class));
    }

    public record Filter(
            @Nullable UUID batchId,
            @Nullable String field,
            @Nullable String operation) {

        private Map<String, @Nullable Object> params() {
            Map<String, @Nullable Object> params = new HashMap<>();
            params.put("batchId", batchId);
            params.put("field", field);
            params.put("operation", operation);
            return params;
        }
    }

    public record CorrectionView(
            long id,
            UUID batchId,
            int sourceRowNumber,
            long salesTransactionId,
            String field,
            String errorCode,
            String operation,
            @Nullable String operationParamsJson,
            @Nullable String originalValue,
            @Nullable String correctedValue,
            BigDecimal confidence,
            String severity,
            String aiExplanation,
            String aiProvider,
            String aiModel,
            String promptVersion,
            UUID aiRequestId,
            OffsetDateTime appliedAt) {}
}
