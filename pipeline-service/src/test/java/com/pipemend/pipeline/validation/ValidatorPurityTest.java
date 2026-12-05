package com.pipemend.pipeline.validation;

import static org.assertj.core.api.Assertions.assertThat;

import com.pipemend.pipeline.batch.RawRecord;
import com.pipemend.pipeline.batch.RawRecordReader;
import com.pipemend.pipeline.schema.FieldSpec;
import com.pipemend.pipeline.schema.SchemaDefinition;
import com.pipemend.pipeline.schema.SchemaTestSupport;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.springframework.batch.infrastructure.item.ExecutionContext;
import org.springframework.core.io.FileSystemResource;

/** AC-06.4: the validator is pure, so the same instance can serve the first validation and the revalidation. */
class ValidatorPurityTest {

    private static final Path SAMPLES = Path.of("..", "data", "samples");
    private static final Set<String> PACKAGE_CLASSES =
            Set.of("ErrorCode", "Text", "Validator", "Violation", "Whitespace");
    // SchemaLoader is the schema class that reads the YAML; the rest of that package is data.
    private static final List<String> FORBIDDEN = List.of(
            "java/io/",
            "java/nio/",
            "java/net/",
            "java/sql/",
            "javax/sql/",
            "org/springframework/",
            "java/lang/System",
            "java/util/Random",
            "java/lang/Thread",
            "SchemaLoader");

    private final SchemaDefinition schema = SchemaTestSupport.realSchema();

    @Test
    void ac_06_4_theValidatorDependsOnlyOnItsSchemaAndItsClock() throws Exception {
        Constructor<?>[] constructors = Validator.class.getDeclaredConstructors();
        assertThat(constructors).hasSize(1);
        assertThat(constructors[0].getParameterTypes()).containsExactly(SchemaDefinition.class, Clock.class);
        assertThat(Arrays.stream(Validator.class.getDeclaredFields())
                        .filter(field -> !Modifier.isStatic(field.getModifiers()))
                        .map(Field::getType))
                .isNotEmpty()
                .allMatch(type -> type == SchemaDefinition.class || type == Clock.class || type == Map.class);
        assertThat(Validator.class.getAnnotations()).isEmpty();

        // From Validator.class itself: the test output has the same package, and its classes do use java/nio.
        Path directory =
                Path.of(Validator.class.getResource("Validator.class").toURI()).getParent();
        List<Path> classes;
        try (Stream<Path> listing = Files.list(directory)) {
            classes = listing.filter(path -> path.toString().endsWith(".class")).toList();
        }
        assertThat(classes)
                .extracting(path -> path.getFileName().toString().replaceFirst("[$.].*", ""))
                .containsAll(PACKAGE_CLASSES)
                .allMatch(PACKAGE_CLASSES::contains);
        for (Path file : classes) {
            String bytecode = new String(Files.readAllBytes(file), StandardCharsets.ISO_8859_1);
            assertThat(FORBIDDEN).as(file.getFileName().toString()).noneMatch(bytecode::contains);
        }
    }

    @Test
    void ac_06_4_theSameClockGivesTheSameViolations() throws Exception {
        Validator first = new Validator(schema, ValidatorTest.CLOCK);
        Validator second = new Validator(schema, ValidatorTest.CLOCK);
        List<Map<String, String>> records = new ArrayList<>();
        for (String sample : List.of("clean-1k.csv", "dirty-1k.csv")) {
            for (RawRecord record : read(sample)) {
                if (record instanceof RawRecord.Parsed parsed) {
                    records.add(toFields(parsed));
                }
            }
        }
        assertThat(records).hasSize(1998);

        Map<Integer, List<Violation>> byFirst = new TreeMap<>();
        for (int i = 0; i < records.size(); i++) {
            byFirst.put(i, first.validate(records.get(i)));
            assertThat(second.validate(records.get(i))).as("record %d", i).isEqualTo(byFirst.get(i));
        }
        assertThat(byFirst.values()).anyMatch(violations -> !violations.isEmpty());
        for (int i = records.size() - 1; i >= 0; i--) {
            assertThat(first.validate(records.get(i))).as("record %d again", i).isEqualTo(byFirst.get(i));
        }

        // ac_06_7 has the row one second after the clock as OUT_OF_RANGE; a later clock makes it valid.
        Map<String, String> record = ValidatorTest.validRecord();
        record.put("invoice_date", "2026-10-06 00:00:01");
        assertThat(first.validate(record)).isNotEmpty();
        Clock later = Clock.offset(ValidatorTest.CLOCK, Duration.ofDays(2));
        assertThat(new Validator(schema, later).validate(record)).isEmpty();
    }

    private Map<String, String> toFields(RawRecord.Parsed record) {
        Map<String, String> fields = new HashMap<>();
        for (FieldSpec field : schema.fields()) {
            fields.put(field.name(), record.valuesByHeader().get(field.sourceHeader()));
        }
        return fields;
    }

    private static List<RawRecord> read(String file) throws Exception {
        RawRecordReader reader = new RawRecordReader(new FileSystemResource(SAMPLES.resolve(file)));
        reader.open(new ExecutionContext());
        List<RawRecord> records = new ArrayList<>();
        for (RawRecord record = reader.read(); record != null; record = reader.read()) {
            records.add(record);
        }
        reader.close();
        return records;
    }
}
