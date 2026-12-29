package io.github.matheuslealpa.apicore.it;

import io.github.matheuslealpa.apicore.summary.ApiCoreSummaryAutoConfiguration;
import io.github.matheuslealpa.apicore.summary.SummaryExecutor;
import org.junit.jupiter.api.Test;

import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;

class SummaryDisabledTests {

    private final WebApplicationContextRunner runner = new WebApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(ApiCoreSummaryAutoConfiguration.class));

    @Test
    void desligaPelaPropriedade() {
        runner.withPropertyValues("api-core.summary.enabled=false").run(context -> assertThat(context)
                .hasNotFailed().doesNotHaveBean(ApiCoreSummaryAutoConfiguration.class));
    }

    @Test
    void semJpaOContextoSobe() {
        runner.run(context -> assertThat(context).hasNotFailed().doesNotHaveBean(SummaryExecutor.class));
    }
}
