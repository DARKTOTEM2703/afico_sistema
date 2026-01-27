# Afico Core Banking - Documentation Index

Complete documentation for the Afico microfinance loan management system.

## 📚 Documentation Structure

### For Getting Started
- **[Introduction](./getting-started/introduction.mdx)** - Overview and key features
- **[Quick Start](./getting-started/quick-start.mdx)** - Get running in 5 minutes
- **[Installation](./getting-started/installation.mdx)** - Detailed setup guide
- **[Configuration](./getting-started/configuration.mdx)** - Environment variables

### For Development
- **[Core Concepts](./concepts/loans.md)** - Business domain explanation
- **[Architecture](./architecture/hexagonal.md)** - System design and patterns
- **[API Reference](/api/loans/overview)** - All endpoints with examples

### For Deployment
- **[Docker Deployment](./deployment/docker.md)** - Local and production setup
- **[Environment Variables](./deployment/environment-variables.md)** - Configuration guide
- **[Kubernetes](./deployment/kubernetes.md)** - Scaling and orchestration

### For Decision Making
- **[ADR-001: Hexagonal Architecture](./wiki/adr-001-hexagonal-architecture.md)** - Why we chose this design
- **[ADR-002: Technology Stack](./wiki/adr-002-technology-stack.md)** - Technology decisions

## 🚀 Quick Navigation

### I want to...

**Get started quickly**
→ [Quick Start](./getting-started/quick-start.mdx)

**Understand the business logic**
→ [Loans Concept](./concepts/loans.md)

**Call the API**
→ [API Reference](./api/loans/overview.mdx)

**Deploy to production**
→ [Docker Deployment](./deployment/docker.md)

**Understand the architecture**
→ [Hexagonal Architecture](./wiki/adr-001-hexagonal-architecture.md)

**Add a new feature**
→ [Architecture Guide](./architecture/hexagonal.md)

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
