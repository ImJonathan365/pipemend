package com.pipemend.pipeline.batch;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.pipemend.pipeline.PostgresTestConfiguration;
import com.pipemend.pipeline.schema.SchemaDefinition;
import com.pipemend.pipeline.triage.TriageOutcome;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.batch.infrastructure.item.Chunk;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * NFR-09 counters with the real transaction manager of the chunks: they move on commit only (D284). The records come
 * from the real processor, so each outcome is the one the job would write.
 */
@SpringBootTest
@Import(PostgresTestConfiguration.class)
class RecordMetricsListenerTest {

    @Autowired
    PlatformTransactionManager transactions;

    @Autowired
    SchemaDefinition schema;

    private MeterRegistry meters;
    private RecordMetricsListener listener;
    private Chunk<ProcessedRecord> chunk;

    @BeforeEach
    void setUp() throws Exception {
        meters = new SimpleMeterRegistry();
        listener = new RecordMetricsListener(meters);
        UUID batchId = UUID.randomUUID();
        Map<String, String> spaced = RecordTestSupport.validRow();
        spaced.put("Country", "  United Kingdom ");
        Map<String, String> unknown = RecordTestSupport.validRow();
        unknown.put("Country", "Atlantis");
        ProcessedRecord direct = RecordTestSupport.processor(batchId, schema, request -> {
                    throw new AssertionError("a valid record never reaches the AI");
                })
                .process(new RawRecord.Parsed(1, RecordTestSupport.validRow()));
        ProcessedRecord corrected = RecordTestSupport.processor(
                        batchId, schema, RecordTestSupport.autoFixable("Outer spaces", RecordTestSupport.STRIP))
                .process(new RawRecord.Parsed(2, spaced));
        ProcessedRecord quarantined = RecordTestSupport.processor(
                        batchId, schema, request -> new TriageOutcome.Unavailable("ai-service is unreachable"))
                .process(new RawRecord.Parsed(3, unknown));
        chunk = new Chunk<>(direct, direct, corrected, quarantined);
    }

    @Test
    void nfr_09_aCommittedChunkCountsEachOutcomeAndEachReason() {
        new TransactionTemplate(transactions).executeWithoutResult(status -> listener.afterWrite(chunk));

        assertThat(count(RecordMetricsListener.PROCESSED, "outcome", "direct")).isEqualTo(2);
        assertThat(count(RecordMetricsListener.PROCESSED, "outcome", "auto_corrected"))
                .isEqualTo(1);
        assertThat(count(RecordMetricsListener.PROCESSED, "outcome", "quarantined"))
                .isEqualTo(1);
        assertThat(count(RecordMetricsListener.QUARANTINE, "reason", "AI_UNAVAILABLE"))
                .isEqualTo(1);
    }

    @Test
    void d284_aChunkThatRollsBackCountsNothing() {
        assertThatThrownBy(() -> new TransactionTemplate(transactions).executeWithoutResult(status -> {
                    listener.afterWrite(chunk);
                    throw new IllegalStateException("the chunk fails after the write");
                }))
                .isInstanceOf(IllegalStateException.class);

        assertThat(meters.getMeters()).isEmpty();
    }

    @Test
    void d284_aChunkMarkedRollbackOnlyCountsNothingEither() {
        new TransactionTemplate(transactions).executeWithoutResult(status -> {
            listener.afterWrite(chunk);
            status.setRollbackOnly();
        });

        assertThat(meters.getMeters()).isEmpty();
    }

    private double count(String name, String tag, String value) {
        return meters.get(name).tag(tag, value).counter().count();
    }
}
