package com.pipemend.pipeline.samples;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * What the root .dockerignore lets into the pipeline-service build context (FR-03, D298, D304). The real
 * .dockerignore is copied next to fictitious files, so the repository's own .env is never part of the build, and
 * Docker itself exports the resulting context: FROM scratch pulls nothing.
 */
class DockerBuildContextTest {

    private static final Set<String> ALLOWED = Set.of(
            "pipeline-service/gradlew",
            "pipeline-service/settings.gradle.kts",
            "pipeline-service/build.gradle.kts",
            "pipeline-service/gradle/wrapper/gradle-wrapper.properties",
            "pipeline-service/src/main/java/App.java",
            "data/samples/clean-1k.csv");

    private static final List<String> EXCLUDED = List.of(
            ".env",
            ".env.local",
            ".env.example",
            ".git/HEAD",
            "data/raw/online_retail.csv",
            "data/samples/dirty-1k.labels.csv",
            "docs/README.md",
            "ai-service/app/main.py",
            "pipeline-service/src/test/java/AppTest.java",
            "pipeline-service/build/libs/app.jar",
            "pipeline-service/.gradle/cache");

    @TempDir
    Path work;

    @Test
    void d298_onlyTheAllowListEntersTheContextAndNeverAnEnvFile() throws Exception {
        Path context = work.resolve("context");
        for (String file : Stream.concat(ALLOWED.stream(), EXCLUDED.stream()).toList()) {
            Path path = context.resolve(file);
            Files.createDirectories(path.getParent());
            Files.writeString(path, "fictitious " + file + "\n");
        }
        Files.copy(repositoryRoot().resolve(".dockerignore"), context.resolve(".dockerignore"));

        Set<String> sent = exportContext(context, work.resolve("out"));

        assertThat(sent)
                .noneMatch(file -> Path.of(file).getFileName().toString().startsWith(".env"));
        assertThat(sent).containsExactlyInAnyOrderElementsOf(ALLOWED);
    }

    private static Path repositoryRoot() {
        // Gradle runs the tests from pipeline-service.
        Path root = Path.of("..").toAbsolutePath().normalize();
        assertThat(root.resolve(".dockerignore")).isRegularFile();
        return root;
    }

    private static Set<String> exportContext(Path context, Path out) throws IOException, InterruptedException {
        Path log = out.resolveSibling("docker-build.log");
        ProcessBuilder builder = new ProcessBuilder(
                        "docker", "build", "--output", "type=local,dest=" + out, "-f", "-", context.toString())
                .redirectErrorStream(true)
                .redirectOutput(log.toFile());
        builder.environment().put("DOCKER_BUILDKIT", "1");
        Process docker = builder.start();
        try (OutputStream stdin = docker.getOutputStream()) {
            stdin.write("FROM scratch\nCOPY . /\n".getBytes(StandardCharsets.UTF_8));
        }
        boolean finished = docker.waitFor(2, TimeUnit.MINUTES);
        assertThat(finished).as("docker build finished").isTrue();
        assertThat(docker.exitValue()).as(Files.readString(log)).isZero();
        try (Stream<Path> files = Files.walk(out)) {
            return files.filter(Files::isRegularFile)
                    .map(file -> out.relativize(file).toString().replace('\\', '/'))
                    .collect(Collectors.toSet());
        }
    }
}
