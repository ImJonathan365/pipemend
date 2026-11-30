package com.pipemend.pipeline.samples;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Stream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * The samples packaged in the image (FR-03). A sample is only ever opened through a path this listing produced: the
 * requested name is matched against it, never resolved against the directory (D301).
 */
@Component
public class SampleCatalog {

    private static final Logger log = LoggerFactory.getLogger(SampleCatalog.class);

    private final Path directory;

    public SampleCatalog(@Value("${pipemend.samples-dir}") Path directory) {
        this.directory = directory;
        // D302: an empty listing, not a failed startup, but a missing directory must not pass in silence.
        if (!Files.isDirectory(directory)) {
            log.warn("The samples directory {} does not exist; no sample is listed.", directory);
        }
    }

    /** Sorted by name. Only .csv until FR-02 (D303); ground truth files are never samples (D299). */
    public List<Sample> list() {
        if (!Files.isDirectory(directory)) {
            return List.of();
        }
        try (Stream<Path> files = Files.list(directory)) {
            return files.filter(Files::isRegularFile)
                    .map(path -> new Sample(path.getFileName().toString(), path))
                    .filter(sample -> {
                        String name = sample.name().toLowerCase(Locale.ROOT);
                        return name.endsWith(".csv") && !name.endsWith(".labels.csv");
                    })
                    .sorted(Comparator.comparing(Sample::name))
                    .toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Case-sensitive exact match against the listing. */
    public Optional<Sample> find(String name) {
        return list().stream().filter(sample -> sample.name().equals(name)).findFirst();
    }

    public record Sample(String name, Path path) {

        long sizeBytes() {
            try {
                return Files.size(path);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
    }
}
