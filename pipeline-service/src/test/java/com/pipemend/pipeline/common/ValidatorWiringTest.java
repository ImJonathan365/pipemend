package com.pipemend.pipeline.common;

import static org.assertj.core.api.Assertions.assertThat;

import com.pipemend.pipeline.PostgresTestConfiguration;
import com.pipemend.pipeline.evaluation.AiServiceContainer;
import com.pipemend.pipeline.policy.CorrectionApplier;
import com.pipemend.pipeline.validation.Validator;
import java.lang.reflect.Field;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Import;

/**
 * AC-06.4 on the real wiring: one Validator for the whole context, and it is the one CorrectionApplier revalidates
 * with. The step-scoped RecordProcessor takes that same bean by type, so it validates with it too. Same configuration
 * as Ac203MockEvaluationTest, so the context is shared.
 */
@SpringBootTest
@Import({PostgresTestConfiguration.class, AiServiceContainer.class})
class ValidatorWiringTest {

    @Autowired
    ConfigurableApplicationContext context;

    @Test
    void ac_06_4_theRevalidationUsesTheSameValidatorAsTheFirstValidation() throws Exception {
        String[] names = context.getBeanNamesForType(Validator.class);
        assertThat(names).hasSize(1);
        assertThat(context.isSingleton(names[0])).isTrue();

        Field field = CorrectionApplier.class.getDeclaredField("validator");
        field.setAccessible(true);
        assertThat(field.get(context.getBean(CorrectionApplier.class))).isSameAs(context.getBean(Validator.class));
    }
}
