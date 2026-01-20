package com.afico.infrastructure.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.transaction.annotation.EnableTransactionManagement;

/**
 * PersistenceConfig - JPA and Transaction Configuration
 * Configures Spring Data JPA and transaction management for the Afico Core system.
 */
@Configuration
@EnableJpaRepositories(basePackages = "com.afico.infrastructure.adapter.out.persistence")
@EnableTransactionManagement
public class PersistenceConfig {
    // Configuration beans for JPA and transaction management
    // TODO: Configure connection pooling (HikariCP)
    // TODO: Configure Hibernate caching strategy
}
