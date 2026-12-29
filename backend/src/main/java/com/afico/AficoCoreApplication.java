package com.afico;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.scheduling.annotation.EnableScheduling;

import java.time.Clock;
import java.time.ZoneId;
import java.util.TimeZone;

/**
 * AficoCoreApplication - Main Spring Boot Application Entry Point
 * Afico Core Banking System - SRS v2.2
 * Stack: Java 17, Spring Boot 3.2, Maven, PostgreSQL 15, Lombok
 * Architecture: Hexagonal (Ports & Adapters)
 * 
 * @EnableScheduling - Habilita tareas programadas (@Scheduled)
 */
@SpringBootApplication
@ComponentScan(basePackages = {"com.afico"})
@EnableScheduling
public class AficoCoreApplication {

    /** Zona del negocio: "hoy" y los vencimientos no pueden depender de la zona del servidor (UTC en la nube). */
    static final String DEFAULT_TIMEZONE = "America/Merida";

    public static void main(String[] args) {
        String zone = System.getenv().getOrDefault("APP_TIMEZONE", DEFAULT_TIMEZONE);
        TimeZone.setDefault(TimeZone.getTimeZone(ZoneId.of(zone)));
        SpringApplication.run(AficoCoreApplication.class, args);
    }

    @Bean
    Clock clock() {
        return Clock.systemDefaultZone();
    }
}
