package com.pipemend.pipeline.batch;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.pipemend.pipeline.PostgresTestConfiguration;
import com.pipemend.pipeline.evaluation.AiServiceContainer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.job.parameters.JobParametersBuilder;
import org.springframework.batch.core.launch.JobOperator;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.Step;
import org.springframework.batch.core.step.StepExecution;
import org.springframework.batch.core.step.item.ChunkOrientedStep;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * AC-13.2: the records step commits in chunks of the default size, 100. Same configuration as Ac203MockEvaluationTest,
 * so the context is shared.
 */
@SpringBootTest
@Import({PostgresTestConfiguration.class, AiServiceContainer.class})
class ChunkSizeTest {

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

    @Value("${pipemend.chunk-size}")
    int chunkSize;

    @Test
    void ac_13_2_theRecordsStepCommitsInChunksOfOneHundred() throws Exception {
        assertThat(chunkSize).isEqualTo(100);
        UUID batchId = receive(Files.readAllBytes(SAMPLES.resolve("clean-1k.csv")));

        JobExecution execution = launch(batchId);

        assertThat(execution.getStatus()).isEqualTo(BatchStatus.COMPLETED);
        StepExecution step = execution.getStepExecutions().stream()
                .filter(s -> s.getStepName().equals("processRecordsStep"))
                .findFirst()
                .orElseThrow();
        assertThat(step.getExecutionContext().getString(Step.STEP_TYPE_KEY))
                .isEqualTo(ChunkOrientedStep.class.getName());
        assertThat(step.getReadCount()).isEqualTo(1000);
        assertThat(step.getWriteCount()).isEqualTo(1000);
        assertThat(step.getRollbackCount()).isZero();
        // Spring Batch 6.0 ChunkOrientedStep.processChunkSequentially counts a commit after each written chunk and
        // returns before counting when the last read finds nothing, so 1000 rows in chunks of 100 are 10 commits.
        assertThat(step.getCommitCount()).isEqualTo(10);
    }

    private UUID receive(byte[] content) throws Exception {
        UUID batchId = UUID.randomUUID();
        Files.createDirectories(inbox.directory(batchId));
        Files.write(inbox.directory(batchId).resolve("source.csv"), content);
        jdbc.sql("""
                        INSERT INTO ingestion_batch (id, source_filename, source_type, source_checksum,
                            source_size_bytes, schema_name, schema_version, status)
                        VALUES (:id, 'clean-1k.csv', 'CSV', :checksum, :size, 'sales_transaction', '1', 'RECEIVED')
                        """)
                .param("id", batchId)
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
