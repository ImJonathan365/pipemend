package com.pipemend.pipeline.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import com.pipemend.pipeline.PostgresTestConfiguration;
import com.pipemend.pipeline.batch.ProcessedRecord;
import com.pipemend.pipeline.batch.RawRecord;
import com.pipemend.pipeline.batch.RecordTestSupport;
import com.pipemend.pipeline.schema.SchemaDefinition;
import com.pipemend.pipeline.triage.TriageOutcome;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.springframework.batch.infrastructure.item.Chunk;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import tools.jackson.databind.json.JsonMapper;

/**
 * AC-13.2: the writers of a chunk use JDBC batches. The DataSource is the real one behind a JDK proxy that only counts
 * the calls of each prepared statement and hands every call to the real object, so the rows reach the real PostgreSQL.
 */
@SpringBootTest
@Import(PostgresTestConfiguration.class)
class BatchWriteTest {

    private static final Pattern INSERT_INTO = Pattern.compile("INSERT INTO (\\w+)");

    @Autowired
    DataSource dataSource;

    @Autowired
    JdbcClient jdbc;

    @Autowired
    JsonMapper json;

    @Autowired
    SchemaDefinition schema;

    private final Map<String, Map<String, Integer>> callsByTable = new HashMap<>();

    @Test
    void ac_13_2_eachTableOfAChunkIsWrittenWithOneJdbcBatch() throws Exception {
        UUID batchId = insertBatch();
        List<ProcessedRecord> chunk = new ArrayList<>();
        for (int row = 1; row <= 100; row++) {
            Map<String, String> raw = RecordTestSupport.validRow();
            if (row % 10 == 0) {
                raw.put("Country", "  United Kingdom ");
                chunk.add(byAi(batchId, new RawRecord.Parsed(row, raw)));
            } else if (row % 10 == 5) {
                raw.put("Price", "2,55");
                chunk.add(unavailable(batchId, new RawRecord.Parsed(row, raw)));
            } else {
                chunk.add(unavailable(batchId, new RawRecord.Parsed(row, raw)));
            }
        }
        DataSource counting = proxy(DataSource.class, dataSource);
        ProcessedRecordWriter writer = new ProcessedRecordWriter(
                new SalesTransactionWriter(counting),
                new CorrectionLogWriter(counting, json),
                new QuarantineWriter(counting, json));

        writer.write(new Chunk<>(chunk));

        // 80 direct and 10 auto-corrected with one correction each; 10 quarantined.
        Map<String, Integer> rows = Map.of("sales_transaction", 90, "correction_log", 10, "quarantine_record", 10);
        assertThat(callsByTable).containsOnlyKeys(rows.keySet());
        rows.forEach((table, expected) -> {
            assertThat(callsByTable.get(table))
                    .as(table)
                    .containsEntry("prepareStatement", 1)
                    .containsEntry("addBatch", expected)
                    .containsEntry("executeBatch", 1)
                    .doesNotContainKeys("executeUpdate", "execute", "executeLargeUpdate");
            assertThat(jdbc.sql("SELECT count(*) FROM " + table + " WHERE batch_id = :id")
                            .param("id", batchId)
                            .query(Integer.class)
                            .single())
                    .as(table)
                    .isEqualTo(expected);
        });
        assertThat(jdbc.sql("SELECT count(*) FROM sales_transaction WHERE batch_id = :id AND load_origin = 'DIRECT'")
                        .param("id", batchId)
                        .query(Integer.class)
                        .single())
                .isEqualTo(80);
    }

    /** Counts the calls of the statements and delegates everything, getMetaData, unwrap and close included. */
    @SuppressWarnings("unchecked")
    private <T> T proxy(Class<T> type, T target) {
        return (T) Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] {type}, (proxy, method, args) -> {
            Object result = invoke(target, method, args);
            if (result instanceof Connection connection && method.getName().equals("getConnection")) {
                return proxy(Connection.class, connection);
            }
            if (result instanceof PreparedStatement statement
                    && method.getName().equals("prepareStatement")
                    && args[0] instanceof String sql) {
                Matcher insert = INSERT_INTO.matcher(sql);
                if (insert.find()) {
                    String table = insert.group(1);
                    count(table, "prepareStatement");
                    return Proxy.newProxyInstance(
                            PreparedStatement.class.getClassLoader(),
                            new Class<?>[] {PreparedStatement.class},
                            counting(table, statement));
                }
            }
            return result;
        });
    }

    private InvocationHandler counting(String table, PreparedStatement statement) {
        return (proxy, method, args) -> {
            count(table, method.getName());
            return invoke(statement, method, args);
        };
    }

    private void count(String table, String call) {
        callsByTable.computeIfAbsent(table, t -> new HashMap<>()).merge(call, 1, Integer::sum);
    }

    private static Object invoke(Object target, Method method, Object[] args) throws Throwable {
        try {
            return method.invoke(target, args);
        } catch (InvocationTargetException e) {
            throw e.getCause();
        }
    }

    /** Through the real applier, with an AUTO_FIXABLE answer that proposes TRIM for every violation. */
    private ProcessedRecord byAi(UUID batchId, RawRecord record) {
        return RecordTestSupport.processor(
                        batchId, schema, RecordTestSupport.autoFixable("Outer spaces", RecordTestSupport.STRIP))
                .process(record);
    }

    private ProcessedRecord unavailable(UUID batchId, RawRecord record) {
        return RecordTestSupport.processor(
                        batchId, schema, request -> new TriageOutcome.Unavailable("ai-service is unreachable"))
                .process(record);
    }

    private UUID insertBatch() {
        UUID id = UUID.randomUUID();
        jdbc.sql("""
                        INSERT INTO ingestion_batch (id, source_filename, source_type, source_checksum,
                            source_size_bytes, schema_name, schema_version, status)
                        VALUES (:id, 'sample.csv', 'CSV', :checksum, 1, 'sales_transaction', '1', 'RUNNING')
                        """)
                .param("id", id)
                .param("checksum", id.toString().replace("-", "").repeat(2))
                .update();
        return id;
    }
}
