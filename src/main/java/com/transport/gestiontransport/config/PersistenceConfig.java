package com.transport.gestiontransport.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

@Configuration
@org.springframework.context.annotation.Import(TimeConfig.class)
@EnableJpaAuditing(dateTimeProviderRef = "transportDateTimeProvider")
public class PersistenceConfig {
}
