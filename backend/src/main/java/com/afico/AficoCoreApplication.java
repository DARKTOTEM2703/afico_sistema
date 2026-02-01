package com.afico;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * AficoCoreApplication - Main Spring Boot Application Entry Point
 * Afico Core Banking System - SRS v2.2
 * Stack: Java 17, Spring Boot 3.2, Maven, PostgreSQL 15, Lombok
 * Architecture: Hexagonal (Ports & Adapters)
 * 
 * @EnableScheduling - Habilita tareas programadas (@Scheduled)
 * @EnableCaching - Habilita Redis cache (@Cacheable)
 */
@SpringBootApplication
@ComponentScan(basePackages = {"com.afico"})
@EnableScheduling
@EnableCaching
public class AficoCoreApplication {

    public static void main(String[] args) {
        SpringApplication.run(AficoCoreApplication.class, args);
    }
}
