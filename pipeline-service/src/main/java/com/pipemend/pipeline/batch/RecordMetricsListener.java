package com.pipemend.pipeline.batch;

import com.pipemend.pipeline.transform.SalesTransaction;
import io.micrometer.core.instrument.MeterRegistry;
import java.util.EnumMap;
import java.util.Map;
import org.springframework.batch.core.listener.ItemWriteListener;
import org.springframework.batch.infrastructure.item.Chunk;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * pipemend.records.processed and pipemend.quarantine of NFR-09. afterWrite still runs inside the chunk transaction, so
 * the counts wait for its commit (D284): a chunk that rolls back counts nothing, as nothing of it reached the tables.
 */
public final class RecordMetricsListener implements ItemWriteListener<ProcessedRecord> {

    static final String PROCESSED = "pipemend.records.processed";
    static final String QUARANTINE = "pipemend.quarantine";

    private final MeterRegistry meters;

    public RecordMetricsListener(MeterRegistry meters) {
        this.meters = meters;
    }

    @Override
    public void afterWrite(Chunk<? extends ProcessedRecord> items) {
        long direct = 0;
        long autoCorrected = 0;
        Map<ProcessedRecord.QuarantineReason, Long> quarantined = new EnumMap<>(ProcessedRecord.QuarantineReason.class);
        for (ProcessedRecord record : items) {
            switch (record) {
                case ProcessedRecord.Loaded loaded -> {
                    if (loaded.transaction().loadOrigin() == SalesTransaction.LoadOrigin.DIRECT) {
                        direct++;
                    } else {
                        autoCorrected++;
                    }
                }
                case ProcessedRecord.Quarantined q -> quarantined.merge(q.reason(), 1L, Long::sum);
            }
        }
        long directCount = direct;
        long autoCorrectedCount = autoCorrected;
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                count(PROCESSED, "outcome", "direct", directCount);
                count(PROCESSED, "outcome", "auto_corrected", autoCorrectedCount);
                quarantined.forEach((reason, n) -> {
                    count(PROCESSED, "outcome", "quarantined", n);
                    count(QUARANTINE, "reason", reason.name(), n);
                });
            }
        });
    }

    private void count(String name, String tag, String value, long amount) {
        if (amount > 0) {
            meters.counter(name, tag, value).increment(amount);
        }
    }
}
