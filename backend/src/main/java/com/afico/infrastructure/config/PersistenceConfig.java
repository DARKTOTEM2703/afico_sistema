package com.afico.infrastructure.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.transaction.annotation.EnableTransactionManagement;

/**
 * PersistenceConfig - JPA and Transaction Configuration
 * Configures Spring Data JPA and transaction management for the Afico Core system.
 * 
 * HikariCP Connection Pooling:
 * - Configured in application.properties with optimized settings
 * - Maximum pool size: 20 connections
 * - Minimum idle: 5 connections
 * - Connection timeout: 30 seconds
 * - Leak detection threshold: 60 seconds
 * 
 * Hibernate Second Level Cache:
 * - Enabled with EhCache (JSR-107 JCache provider)
 * - Entity cache: Users (1hr), Loans (15min), Clients (30min), Payments (10min)
 * - Query cache: 5 minutes TTL
 * - Configuration: ehcache.xml
 */
@Configuration
@EnableJpaRepositories(basePackages = {
    "com.afico.infrastructure.adapter.out.persistence",
    "com.afico.infrastructure.repository"
})
@EnableTransactionManagement
public class PersistenceConfig {
    // All configuration is in application.properties and ehcache.xml
    // HikariCP is auto-configured by Spring Boot with optimized settings
    // Hibernate second level cache uses EhCache via JCache API
}

