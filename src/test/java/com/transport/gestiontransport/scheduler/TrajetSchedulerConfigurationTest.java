package com.transport.gestiontransport.scheduler;

import com.transport.gestiontransport.service.PaiementService;
import com.transport.gestiontransport.service.TrajetService;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class TrajetSchedulerConfigurationTest {
    private final ApplicationContextRunner context = new ApplicationContextRunner()
            .withInitializer(c -> c.getEnvironment().getPropertySources().remove("systemEnvironment"))
            .withUserConfiguration(TrajetScheduler.class)
            .withBean(TrajetService.class, () -> mock(TrajetService.class))
            .withBean(PaiementService.class, () -> mock(PaiementService.class));

    @Test void enabledByDefault() {
        context.run(c -> assertThat(c).hasSingleBean(TrajetScheduler.class));
    }

    @Test void disabledExplicitly() {
        context.withPropertyValues("app.scheduling.enabled=false")
                .run(c -> assertThat(c).doesNotHaveBean(TrajetScheduler.class));
    }
}
