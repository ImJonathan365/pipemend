package com.pipemend.pipeline.samples;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/**
 * AC-03.3 on the committed samples, through the same catalog the endpoint lists: the image copies these .csv files and
 * leaves the ground truth out (.dockerignore).
 */
class SampleSetTest {

    private static final Path SAMPLES = Path.of("..", "data", "samples");

    @Test
    void ac_03_3_theCatalogListsExactlyTheCurrentMinimumSamples() {
        assertThat(new SampleCatalog(SAMPLES).list())
                .extracting(SampleCatalog.Sample::name)
                .containsExactly(
                        "clean-1k.csv",
                        "dirty-10k.csv",
                        "dirty-1k.csv",
                        "drift-legacy-headers.csv",
                        "raw-natural-2k.csv");
        // FR-02 was cut, so AC-03.3 has no dirty-1k.json (docs/02, owner note of 2026-12-01).
        assertThat(SAMPLES.resolve("dirty-1k.json")).doesNotExist();
    }

    @Test
    void ac_03_3_dirty1kHasItsGroundTruthAndRawNatural2kHasNone() throws Exception {
        assertThat(SAMPLES.resolve("dirty-1k.labels.csv")).isRegularFile();
        assertThat(Files.size(SAMPLES.resolve("dirty-1k.labels.csv"))).isPositive();
        assertThat(SAMPLES.resolve("raw-natural-2k.labels.csv")).doesNotExist();
    }
}
