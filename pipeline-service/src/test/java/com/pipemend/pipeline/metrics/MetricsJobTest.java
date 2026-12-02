package com.pipemend.pipeline.metrics;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.pipemend.pipeline.PostgresTestConfiguration;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.MediaType;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * The metrics of a batch the real job processed agree with its detail (docs/06 B.2), counters and AI calls included.
 * ai-service is down here (PostgresTestConfiguration), so the invalid rows are quarantined without analysis.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(PostgresTestConfiguration.class)
class MetricsJobTest {

    private static final String HEADER =
            "Invoice,StockCode,Description,Quantity,InvoiceDate,Price,Customer ID,Country\n";

    @LocalServerPort
    int port;

    @Autowired
    JsonMapper json;

    @Test
    void ac_15_4_theMetricsOfAProcessedBatchAreItsDetail() {
        RestClient http = RestClient.create("http://localhost:" + port);
        String item = "ITEM " + UUID.randomUUID();
        String csv = HEADER
                + "536365,85123A," + item + ",6,2010-12-01 08:26:00,2.55,17850,United Kingdom\n"
                + "536366,85123A," + item + ",2,2010-12-01 08:28:00,2.55,17850,United Kingdom\n"
                + "536367,85123A," + item + ",6,2010-12-01 08:26:00,2.55,17850,Atlantis\n"
                + "536368,85123A," + item + ",6 units,2010-12-01 08:26:00,2.55,17850,United Kingdom\n";
        MultiValueMap<String, Object> form = new LinkedMultiValueMap<>();
        form.add("file", new ByteArrayResource(csv.getBytes(StandardCharsets.UTF_8)) {
            @Override
            public String getFilename() {
                return "metrics.csv";
            }
        });
        String location = http.post()
                .uri("/api/v1/ingestions")
                .contentType(MediaType.MULTIPART_FORM_DATA)
                .body(form)
                .retrieve()
                .toBodilessEntity()
                .getHeaders()
                .getLocation()
                .toString();
        await().atMost(Duration.ofMinutes(1))
                .until(() -> "COMPLETED".equals(get(http, location).get("status")));
        Map<String, Object> batch = get(http, location);

        Map<String, Object> metrics = get(http, "/api/v1/metrics/summary?batchId=" + batch.get("batchId"));

        Map<String, Object> counts = map(batch.get("counts"));
        assertThat(counts).containsEntry("read", 4).containsEntry("direct", 2).containsEntry("quarantined", 2);
        assertThat(batch.get("aiCalls")).isEqualTo(2);
        assertThat(map(metrics.get("records")))
                .containsEntry("read", counts.get("read"))
                .containsEntry("loadedDirect", counts.get("direct"))
                .containsEntry("autoCorrected", counts.get("autoCorrected"))
                .containsEntry("quarantined", counts.get("quarantined"));
        // AC-08.6: the same definition on both sides, the column of a COMPLETED batch and the rows of ai_call_log.
        assertThat(map(metrics.get("ai"))).containsEntry("calls", batch.get("aiCalls"));
        assertThat(map(metrics.get("quarantineBySeverity"))).containsEntry("UNCLASSIFIED", 2);
    }

    private Map<String, Object> get(RestClient http, String uri) {
        return json.readValue(
                http.get().uri(uri).retrieve().body(String.class), new TypeReference<Map<String, Object>>() {});
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> map(Object value) {
        return (Map<String, Object>) value;
    }
}
