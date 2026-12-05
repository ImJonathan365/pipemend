package com.pipemend.pipeline.batch;

import org.slf4j.MDC;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.listener.JobExecutionListener;

/**
 * Puts the batchId of the job in the MDC of the job thread (NFR-08). The thread is reused by the next batch, so the key
 * is removed when the job ends, whatever its status.
 */
public class BatchMdcListener implements JobExecutionListener {

    static final String BATCH_ID_MDC = "batchId";

    @Override
    public void beforeJob(JobExecution execution) {
        MDC.put(BATCH_ID_MDC, IngestionJobConfiguration.batchId(execution).toString());
    }

    @Override
    public void afterJob(JobExecution execution) {
        MDC.remove(BATCH_ID_MDC);
    }
}
