# 📚 Documentación Afico - Sistema Core Banking

Documentación completa del sistema de gestión de préstamos para microfinanzas Afico.

## 🚀 Inicio Rápido

- **[Instalación (30 min)](./getting-started/installation.mdx)** - Guía de configuración completa
- **[Quick Start (5 min)](./getting-started/quick-start.mdx)** - Empezar en 5 minutos
- **[Ejemplos API](./getting-started/api-examples.mdx)** - Consumir la API (cURL, Python, Node.js)

## 📖 Conceptos y Guías

- **[Préstamos - Conceptos Clave](./concepts/loans.mdx)** - Explicación del dominio de negocio
- **[Configuración de Seguridad](./SECURITY_CONFIGURATION.md)** - ggshield, husky, secretos
- **[Requerimientos del Sistema](./REQUERIMIENTOS.md)** - Features y capacidades

## 🏗️ Arquitectura (Decisiones Técnicas)

- **[ADR-001: Arquitectura Hexagonal](./wiki/adr-001-hexagonal-architecture.md)** - Diseño del sistema
- **[ADR-002: Stack Tecnológico](./wiki/adr-002-technology-stack.md)** - Tecnologías seleccionadas
- **[ADR-003: Sistema GPS Audit](./wiki/adr-003-gps-audit-system.md)** - Rastreo de pagos
- **[ADR-004: WebSocket Tiempo Real](./wiki/adr-004-realtime-websocket.md)** - Notificaciones en vivo

## 📋 URLs de Servicios (Desarrollo Local)

```
- Swagger UI: http://localhost:8888/afico-core/swagger-ui.html
- OpenAPI JSON: http://localhost:8888/afico-core/v3/api-docs
- PostgreSQL: localhost:5433
- MinIO Console: http://localhost:9011
- pgAdmin: http://localhost:8081
```

## 🔍 ¿Qué Busco?

**Quiero empezar rápido**
→ [Quick Start (5 min)](./getting-started/quick-start.mdx)

**Necesito entender los préstamos**
→ [Conceptos de Préstamos](./concepts/loans.mdx)

**Quiero llamar la API**
→ [Ejemplos API (cURL, Python, JS)](./getting-started/api-examples.mdx)

**Necesito entender la arquitectura**
→ [Decisiones Técnicas (ADRs)](./wiki/)

## 📋 Service URLs (Local Development)

| Service | URL | Credentials |
|---------|-----|-----------|
| **Swagger UI** | http://localhost:8888/afico-core/swagger-ui.html | No auth required |
| **OpenAPI JSON** | http://localhost:8888/afico-core/api-docs | No auth required |
| **pgAdmin** | http://localhost:8081 | admin@afico.local / admin |
| **MinIO Console** | http://localhost:9011 | minioadmin / minioadmin |
| **Admin App** | http://localhost:3000 | (dev mode) |
| **Backend API** | http://localhost:8888/afico-core | See authentication |

## 🏗️ Project Structure

```
afico_sistema/
├── backend/                    # Java Spring Boot application
│   ├── src/main/java/
│   │   └── com/afico/
│   │       ├── domain/        # Business logic (Entities, Services)
│   │       ├── application/   # Use cases and DTOs
│   │       └── infrastructure/# REST adapters, DB, external services
│   └── src/main/resources/
│       └── db/migration/      # Flyway SQL migrations
│
├── apps/                       # Frontend applications
│   ├── admin/                 # Admin dashboard (Next.js)
│   ├── cliente/               # Client portal (Next.js)
│   └── cobrador/              # Collector mobile (Next.js)
│
├── docs/                       # This documentation
│   ├── getting-started/       # Onboarding guides
│   ├── api/                   # API reference
│   ├── concepts/              # Business domain
│   ├── deployment/            # Deployment guides
│   ├── architecture/          # System design
│   └── wiki/                  # Decision records (ADRs)
│
└── docker-compose.yml         # Local infrastructure setup
```

## 🔑 Key Concepts

### Hexagonal Architecture
The system uses **Ports & Adapters** pattern:
- **Domain Layer**: Pure business logic
- **Application Layer**: Use cases and orchestration
- **Infrastructure Layer**: REST, Database, External services

This allows us to:
- Change technologies without affecting business logic
- Test without external dependencies
- Run multiple clients (web, mobile) against same backend

### Microfinance Domain
- **Loans**: Principal, interest, amortization schedule
- **Clients**: Personal information, KYC status
- **Payments**: Recording and tracking
- **Cobradores**: Field agents with GPS tracking
- **Applications**: KYC onboarding workflow

## 📖 Documentation Formats

### Markdown (.md)
Conceptual and decision records

### MDX (.mdx)
Interactive guides with embedded code examples

### OpenAPI/Swagger
Auto-generated from Java annotations

## 🔗 External Resources

- [Swagger UI](http://localhost:8888/afico-core/swagger-ui.html) - Live API documentation
- [GitHub Repository](https://github.com/DARKTOTEM2703/afico_sistema)
- [Project Issues](https://github.com/DARKTOTEM2703/afico_sistema/issues)

## 💡 Tips

1. **Learn fastest**: Start with [Quick Start](./getting-started/quick-start.mdx)
2. **Understand business**: Read [Core Concepts](./concepts/loans.md)
3. **Integrate API**: Use [Swagger UI](http://localhost:8888/afico-core/swagger-ui.html)
4. **Debug production**: Check [Deployment Guide](./deployment/docker.md)
5. **Add features**: Understand [Architecture](./architecture/hexagonal.md)

## 📞 Support

- **Issues**: [GitHub Issues](https://github.com/DARKTOTEM2703/afico_sistema/issues)
- **Questions**: Check the relevant documentation section
- **PRs**: Contributions welcome!

---

**Last Updated**: January 2026  
**Status**: ✅ Production Ready  
**Version**: 1.0.0
