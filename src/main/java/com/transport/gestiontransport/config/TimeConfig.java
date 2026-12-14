package com.transport.gestiontransport.config;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class TimeConfig {
    @Bean
    public org.springframework.data.auditing.DateTimeProvider transportDateTimeProvider(Clock clock) {
        return () -> java.util.Optional.of(java.time.LocalDateTime.now(clock));
    }
    @Bean
    public Clock transportClock() { return Clock.system(TransportLocalisation.ZONE); }
}
