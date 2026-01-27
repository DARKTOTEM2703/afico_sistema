package com.afico.infrastructure.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.Components;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * OpenAPI/Swagger Configuration for Afico Core Banking System
 * 
 * This configuration generates an OpenAPI 3.0.3 specification that documents
 * all REST endpoints with proper metadata, authentication requirements, and
 * example payloads.
 * 
 * Access Swagger UI at: http://localhost:8888/swagger-ui.html
 * Access OpenAPI JSON at: http://localhost:8888/api-docs
 * Access OpenAPI YAML at: http://localhost:8888/api-docs.yaml
 */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI customOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("Afico Core Banking API")
                        .version("1.0.0")
                        .description(
                            "RESTful API for Microfinance Loan Management System\n\n" +
                            "## Features\n" +
                            "- Loan creation and management\n" +
                            "- Payment processing with audit trails\n" +
                            "- Loan applications (KYC process)\n" +
                            "- Real-time GPS tracking for collectors\n" +
                            "- WebSocket support for live updates\n" +
                            "- Document storage (MinIO S3-compatible)\n" +
                            "- Role-based access control (RBAC)\n\n" +
                            "## Architecture\n" +
                            "This API follows Hexagonal Architecture patterns with clear separation of concerns:\n" +
                            "- Domain layer: Business rules and entities\n" +
                            "- Application layer: Use cases and services\n" +
                            "- Infrastructure layer: REST adapters, persistence, external services\n\n" +
                            "## Authentication\n" +
                            "JWT Bearer tokens required for all endpoints (except public endpoints)\n"
                        )
                        .contact(new Contact()
                                .name("Afico Development Team")
                                .url("https://example.com")
                                .email("dev@example.com"))
                        .license(new License()
                                .name("Apache 2.0")
                                .url("https://www.apache.org/licenses/LICENSE-2.0.html")))
                .components(new Components()
                        .addSecuritySchemes("Bearer Authentication", new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")
                                .description("JWT Bearer token for API authentication")))
                .addSecurityItem(new SecurityRequirement().addList("Bearer Authentication"));
    }
}
