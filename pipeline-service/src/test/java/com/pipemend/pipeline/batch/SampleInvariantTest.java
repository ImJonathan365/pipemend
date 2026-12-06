package com.pipemend.pipeline.batch;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.pipemend.pipeline.PostgresTestConfiguration;
import com.pipemend.pipeline.evaluation.AiServiceContainer;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.job.parameters.JobParametersBuilder;
import org.springframework.batch.core.launch.JobOperator;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * NFR-06 and AC-11.3 for the packaged samples (docs/08 line 42; dirty-1k is Ac203MockEvaluationTest's): the real job
 * with the mock ai-service, then the batch counters against counts of the tables written here, never the ones the job
 * uses. No label is read; only counts are compared. Same configuration as Ac203MockEvaluationTest, so the context is
 * shared.
 */
@SpringBootTest
@Import({PostgresTestConfiguration.class, AiServiceContainer.class})
class SampleInvariantTest {

    private static final Path SAMPLES = Path.of("..", "data", "samples");

    @Autowired
    JobOperator jobOperator;

    @Autowired
    Job ingestionJob;

    @Autowired
    JobRepository jobRepository;

    @Autowired
    JdbcClient jdbc;

    @Autowired
    Inbox inbox;

    // The row counts are those of docs/10 section 2 for each sample.
    @ParameterizedTest
    @CsvSource({"clean-1k.csv, 1000", "dirty-10k.csv, 10000", "raw-natural-2k.csv, 2000"})
    void nfr_06_aPackagedSampleEndsCompletedWithCountersThatMatchItsTables(String sample, int rows) throws Exception {
        UUID batchId = receive(sample, Files.readAllBytes(SAMPLES.resolve(sample)));

        assertThat(launch(batchId).getStatus()).as(sample).isEqualTo(BatchStatus.COMPLETED);

        Map<String, Object> batch = jdbc.sql("""
                        SELECT status, read_count, direct_count, auto_corrected_count, quarantined_count
                        FROM ingestion_batch WHERE id = :id
                        """).param("id", batchId).query().singleRow();
        assertThat(batch).as(sample).containsEntry("status", "COMPLETED").containsEntry("read_count", rows);
        assertThat(batch.get("direct_count")).as(sample).isEqualTo(count("""
                SELECT count(*) FROM sales_transaction WHERE batch_id = :id AND load_origin = 'DIRECT'
                """, batchId));
        assertThat(batch.get("auto_corrected_count")).as(sample).isEqualTo(count("""
                SELECT count(*) FROM sales_transaction WHERE batch_id = :id AND load_origin = 'AUTO_CORRECTED'
                """, batchId));
        assertThat(batch.get("quarantined_count"))
                .as(sample)
                .isEqualTo(count("SELECT count(*) FROM quarantine_record WHERE batch_id = :id", batchId));
        assertThat((int) batch.get("direct_count")
                        + (int) batch.get("auto_corrected_count")
                        + (int) batch.get("quarantined_count"))
                .as(sample)
                .isEqualTo(rows);

        // Every row number of 1..rows exactly once between the two tables.
        assertThat(jdbc.sql("""
                                WITH written AS (
                                    SELECT source_row_number AS n FROM sales_transaction WHERE batch_id = :id
                                    UNION ALL
                                    SELECT source_row_number FROM quarantine_record WHERE batch_id = :id)
                                SELECT count(*) AS total, count(DISTINCT n) AS distinct_rows, min(n) AS first,
                                    max(n) AS last
                                FROM written
                                """).param("id", batchId).query().singleRow())
                .as(sample)
                .containsEntry("total", (long) rows)
                .containsEntry("distinct_rows", (long) rows)
                .containsEntry("first", 1)
                .containsEntry("last", rows);

        // Corrections belong to AUTO_CORRECTED rows, and every AUTO_CORRECTED row has at least one.
        assertThat(count("""
                        SELECT count(*) FROM correction_log c
                        WHERE c.batch_id = :id AND NOT EXISTS (
                            SELECT 1 FROM sales_transaction s
                            WHERE s.batch_id = c.batch_id AND s.source_row_number = c.source_row_number
                                AND s.load_origin = 'AUTO_CORRECTED')
                        """, batchId)).as(sample).isZero();
        assertThat(count("SELECT count(DISTINCT source_row_number) FROM correction_log WHERE batch_id = :id", batchId))
                .as(sample)
                .isEqualTo(batch.get("auto_corrected_count"));
    }

    private int count(String sql, UUID batchId) {
        return jdbc.sql(sql).param("id", batchId).query(Long.class).single().intValue();
    }

    private UUID receive(String sample, byte[] content) throws IOException {
        UUID batchId = UUID.randomUUID();
        Files.createDirectories(inbox.directory(batchId));
        Files.write(inbox.directory(batchId).resolve("source.csv"), content);
        jdbc.sql("""
                        INSERT INTO ingestion_batch (id, source_filename, source_type, source_checksum,
                            source_size_bytes, schema_name, schema_version, status)
                        VALUES (:id, :name, 'CSV', :checksum, :size, 'sales_transaction', '1', 'RECEIVED')
                        """)
                .param("id", batchId)
                .param("name", sample)
                .param("checksum", checksum(batchId))
                .param("size", content.length)
                .update();
        return batchId;
    }

    private JobExecution launch(UUID batchId) throws Exception {
        JobExecution started = jobOperator.start(
                ingestionJob,
                new JobParametersBuilder()
                        .addString(IngestionJobConfiguration.BATCH_ID, batchId.toString())
                        .addString(IngestionJobConfiguration.SOURCE_CHECKSUM, checksum(batchId))
                        .toJobParameters());
        await().atMost(Duration.ofMinutes(5))
                .until(() -> !jobRepository.getJobExecution(started.getId()).isRunning());
        return jobRepository.getJobExecution(started.getId());
    }

    private static String checksum(UUID batchId) {
        return batchId.toString().replace("-", "").repeat(2);
    }
}
