package com.afico;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.ComponentScan;

/**
 * AficoCoreApplication - Main Spring Boot Application Entry Point
 * Afico Core Banking System - SRS v2.2
 * Stack: Java 17, Spring Boot 3.2, Maven, PostgreSQL 15, Lombok
 * Architecture: Hexagonal (Ports & Adapters)
 */
@SpringBootApplication
@ComponentScan(basePackages = {"com.afico"})
public class AficoCoreApplication {

    public static void main(String[] args) {
        SpringApplication.run(AficoCoreApplication.class, args);
    }
}
