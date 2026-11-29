package com.pipemend.pipeline.batch;

import com.pipemend.pipeline.persistence.IngestionBatchRepository;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.UUID;
import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.listener.JobExecutionListener;

/** Keeps ingestion_batch in step with the job (docs/02 section 5): RUNNING at start, FAILED with its reason at the end. */
public class BatchStatusListener implements JobExecutionListener {

    static final String DURATION = "pipemend.batch.duration";

    private final IngestionBatchRepository batches;
    private final MeterRegistry meters;

    public BatchStatusListener(IngestionBatchRepository batches, MeterRegistry meters) {
        this.batches = batches;
        this.meters = meters;
    }

    @Override
    public void beforeJob(JobExecution execution) {
        batches.markRunning(IngestionJobConfiguration.batchId(execution), execution.getId());
    }

    @Override
    public void afterJob(JobExecution execution) {
        // D286: every job that ends, COMPLETED or FAILED. The end time is not set yet when this runs.
        LocalDateTime start = execution.getStartTime();
        if (start != null) {
            meters.timer(DURATION).record(Duration.between(start, LocalDateTime.now()));
        }
        if (execution.getStatus() != BatchStatus.FAILED) {
            return;
        }
        boolean invariant =
                execution.getAllFailureExceptions().stream().anyMatch(InvariantViolationException.class::isInstance);
        UUID batchId = IngestionJobConfiguration.batchId(execution);
        batches.fail(batchId, invariant ? "INVARIANT_VIOLATION" : "INFRASTRUCTURE_ERROR");
    }
}
