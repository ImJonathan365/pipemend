package com.pipemend.pipeline.batch;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.options;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.pipemend.pipeline.PostgresTestConfiguration;
import com.pipemend.pipeline.persistence.AiCallLogRepository;
import com.pipemend.pipeline.triage.AiClientProperties;
import com.pipemend.pipeline.triage.AiTriagePort;
import com.pipemend.pipeline.triage.HttpAiTriageClient;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.slf4j.MDC;
import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.launch.JobOperator;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.batch.autoconfigure.BatchTaskExecutor;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.core.task.TaskExecutor;
import org.springframework.jdbc.core.simple.JdbcClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * NFR-08 on the ECS lines of a real job: batchId on every line of the job thread, requestId only inside the AI call
 * and equal to its X-Request-Id, sourceRowNumber only while a record is decided, nothing inherited from the thread that
 * launches the job and nothing left in the reused job thread. WireMock answers 400 on 127.0.0.1, which logs an ERROR
 * inside the call; the AC-20.3 context only gets valid answers, which log nothing there.
 */
@SpringBootTest
@Import({PostgresTestConfiguration.class, JobMdcTest.WireMockClient.class})
@ExtendWith(OutputCaptureExtension.class)
class JobMdcTest {

    private static final String HEADER =
            "Invoice,StockCode,Description,Quantity,InvoiceDate,Price,Customer ID,Country\n";
    private static final String VALID =
            "536365,85123A,WHITE HANGING HEART T-LIGHT HOLDER,6,2010-12-01 08:26:00,2.55,17850,United Kingdom\n";
    private static final String UNKNOWN_COUNTRY =
            "536365,85123A,WHITE HANGING HEART T-LIGHT HOLDER,6,2010-12-01 08:26:00,2.55,17850,Atlantis\n";
    private static final String REJECTED = "ai-service rejected request ";

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private static final WireMockServer SERVER =
            new WireMockServer(options().bindAddress("127.0.0.1").dynamicPort());

    static {
        SERVER.start();
        SERVER.stubFor(post(urlEqualTo("/v1/triage")).willReturn(aResponse().withStatus(400)));
    }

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

    @Autowired
    @BatchTaskExecutor
    TaskExecutor batchTaskExecutor;

    @AfterAll
    static void stopServer() {
        SERVER.stop();
    }

    @Test
    void nfr_08_theJobThreadLogsItsBatchAndEachAiCallItsOwnRequestId(CapturedOutput output) throws Exception {
        // Other tests leave batches that the startup reconciliation of this context may still be running.
        await().atMost(Duration.ofMinutes(1))
                .until(() -> jobRepository
                        .findRunningJobExecutions(IngestionJobConfiguration.JOB_NAME)
                        .isEmpty());
        UUID batchId = receive(HEADER + VALID + UNKNOWN_COUNTRY);
        // What RequestIdFilter leaves in an HTTP thread that launches a job (IngestionService).
        String launcherRequestId = UUID.randomUUID().toString();
        MDC.put("requestId", launcherRequestId);
        JobExecution started;
        try {
            started = jobOperator.start(ingestionJob, IngestionJobConfiguration.parameters(batchId, checksum(batchId)));
        } finally {
            MDC.remove("requestId");
        }
        await().atMost(Duration.ofMinutes(1))
                .until(() -> !jobRepository.getJobExecution(started.getId()).isRunning());
        assertThat(jobRepository.getJobExecution(started.getId()).getStatus()).isEqualTo(BatchStatus.COMPLETED);

        List<JsonNode> job = jobLines(output.getOut(), batchId);
        String callId = SERVER.findAll(postRequestedFor(urlEqualTo("/v1/triage"))).stream()
                .filter(request -> batchId.toString().equals(request.getHeader("X-Batch-Id")))
                .map(request -> request.getHeader("X-Request-Id"))
                .findFirst()
                .orElseThrow();
        String logged = jdbc.sql("SELECT request_id FROM ai_call_log WHERE batch_id = :id")
                .param("id", batchId)
                .query(UUID.class)
                .single()
                .toString();

        // The bracketing lines of Spring Batch come before beforeJob and after afterJob.
        assertThat(job.subList(1, job.size() - 1))
                .isNotEmpty()
                .allSatisfy(line ->
                        assertThat(field(line, "batchId")).as(message(line)).isEqualTo(batchId.toString()));
        List<JsonNode> rejected = job.stream()
                .filter(line -> message(line).startsWith(REJECTED + callId))
                .toList();
        assertThat(rejected).hasSize(1);
        assertThat(field(rejected.getFirst(), "requestId")).isEqualTo(callId).isEqualTo(logged);
        assertThat(field(rejected.getFirst(), "sourceRowNumber")).isEqualTo("2");
        assertThat(job.stream().filter(line -> !rejected.contains(line))).allSatisfy(line -> {
            assertThat(field(line, "requestId")).as(message(line)).isNull();
            assertThat(field(line, "sourceRowNumber")).as(message(line)).isNull();
        });
        assertThat(output.getOut()).doesNotContain("\"requestId\":\"" + launcherRequestId + "\"");

        // The job thread serves the next batch: nothing of this one may stay in it.
        CompletableFuture<Map<String, String>> left = new CompletableFuture<>();
        batchTaskExecutor.execute(() -> left.complete(mdc()));
        assertThat(left.get(10, TimeUnit.SECONDS)).doesNotContainKeys("batchId", "requestId", "sourceRowNumber");
    }

    private static Map<String, String> mdc() {
        Map<String, String> copy = MDC.getCopyOfContextMap();
        return copy == null ? Map.of() : new HashMap<>(copy);
    }

    /** The ECS lines of the job thread from "Job ... launched" to "Job ... completed" for this batch, both included. */
    private static List<JsonNode> jobLines(String out, UUID batchId) {
        List<JsonNode> lines = new ArrayList<>();
        boolean inside = false;
        for (String text : out.split("\n")) {
            if (!text.startsWith("{\"@timestamp\"")) {
                continue;
            }
            JsonNode line = JSON.readTree(text);
            if (!line.at("/process/thread/name").asString("").startsWith("ingestion-")) {
                continue;
            }
            boolean ours = message(line).contains("value=" + batchId);
            if (ours && message(line).contains("] launched with")) {
                inside = true;
            }
            if (inside) {
                lines.add(line);
            }
            if (ours && message(line).contains("] completed with")) {
                inside = false;
            }
        }
        assertThat(lines).as("job lines of " + batchId).isNotEmpty();
        assertThat(message(lines.getLast())).contains("] completed with");
        return lines;
    }

    private static String message(JsonNode line) {
        return line.path("message").asString("");
    }

    private static String field(JsonNode line, String name) {
        JsonNode value = line.get(name);
        return value == null ? null : value.asString();
    }

    private UUID receive(String csv) throws IOException {
        byte[] content = csv.getBytes(StandardCharsets.UTF_8);
        UUID batchId = UUID.randomUUID();
        Files.createDirectories(inbox.directory(batchId));
        Files.write(inbox.directory(batchId).resolve("source.csv"), content);
        jdbc.sql("""
                        INSERT INTO ingestion_batch (id, source_filename, source_type, source_checksum,
                            source_size_bytes, schema_name, schema_version, status)
                        VALUES (:id, 'mdc.csv', 'CSV', :checksum, :size, 'sales_transaction', '1', 'RECEIVED')
                        """)
                .param("id", batchId)
                .param("checksum", checksum(batchId))
                .param("size", content.length)
                .update();
        return batchId;
    }

    private static String checksum(UUID batchId) {
        return batchId.toString().replace("-", "").repeat(2);
    }

    /** The real client pointed at WireMock, as IngestionJobTriageTest.WireMockClient. */
    @TestConfiguration(proxyBeanMethods = false)
    static class WireMockClient {

        @Bean
        @Primary
        AiTriagePort wireMockTriage(AiClientProperties defaults, JsonMapper json, AiCallLogRepository callLog) {
            return new HttpAiTriageClient(
                    new AiClientProperties(
                            URI.create(SERVER.baseUrl()), defaults.connectTimeout(), defaults.readTimeout()),
                    json,
                    callLog);
        }
    }
}
