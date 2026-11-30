package com.afico.infrastructure.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.servers.Server;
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
        Server devServer = new Server();
        devServer.setUrl("http://localhost:8888/afico-core");
        devServer.setDescription("Servidor Local de Desarrollo");

        return new OpenAPI()
                .servers(java.util.List.of(devServer))
                .info(new Info()
                        .title("API de Afico - Sistema Core Banking")
                        .version("1.0.0")
                        .description(
                            "API RESTful para Sistema de Gestión de Préstamos de Microfinanzas\n\n" +
                            "## Características\n" +
                            "- Creación y gestión de préstamos\n" +
                            "- Procesamiento de pagos con auditoría\n" +
                            "- Solicitudes de préstamo (proceso KYC)\n" +
                            "- Seguimiento GPS en tiempo real para cobradores\n" +
                            "- Soporte WebSocket para actualizaciones en vivo\n" +
                            "- Almacenamiento de documentos (MinIO compatible S3)\n" +
                            "- Control de acceso basado en roles (RBAC)\n\n" +
                            "## Arquitectura\n" +
                            "Esta API sigue patrones de Arquitectura Hexagonal con separación clara de responsabilidades:\n" +
                            "- Capa de Dominio: Reglas de negocio y entidades\n" +
                            "- Capa de Aplicación: Casos de uso y servicios\n" +
                            "- Capa de Infraestructura: Adaptadores REST, persistencia, servicios externos\n\n" +
                            "## Autenticación\n" +
                            "Se requiere token JWT Bearer para todos los endpoints (excepto endpoints públicos)\n\n" +
                            "## Inicio Rápido\n" +
                            "1. Usa el endpoint `/api-docs` para obtener la especificación OpenAPI\n" +
                            "2. Prueba los endpoints directamente desde esta UI de Swagger\n" +
                            "3. Consulta `/docs` para documentación completa\n"
                        )
                        .contact(new Contact()
                                .name("Equipo de Desarrollo Afico")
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
                                .description("Token JWT Bearer para autenticación de API")))
                .addSecurityItem(new SecurityRequirement().addList("Bearer Authentication"));
    }
}
