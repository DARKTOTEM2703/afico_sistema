# ADR-001: Hexagonal Architecture

**Status**: Accepted  
**Date**: 2026-01-20  
**Deciders**: Development Team  
**Category**: Architecture

## Context

The Afico Core Banking System needed an architecture that would:
1. Support multiple frontends (web, mobile, admin)
2. Isolate business logic from frameworks and external services
3. Enable easy testing without external dependencies
4. Facilitate long-term maintenance and feature additions

## Decision

We chose **Hexagonal Architecture** (Ports & Adapters pattern) because it:
- Clearly separates domain logic from infrastructure concerns
- Makes the business logic testable without dependencies
- Allows multiple "adapters" (REST, GraphQL, WebSocket) to the same use cases
- Reduces coupling to specific technologies

## Architecture Layers

```
┌─────────────────────────────────────────┐
│           Presentation Layer             │
│  (REST Controllers, WebSocket Adapters)  │
└─────────────────┬───────────────────────┘
                  │
┌─────────────────▼───────────────────────┐
│        Application Layer                 │
│  (Use Cases, DTOs, Services)             │
└─────────────────┬───────────────────────┘
                  │
┌─────────────────▼───────────────────────┐
│         Domain Layer                     │
│  (Entities, Value Objects, Business Logic)
└─────────────────┬───────────────────────┘
                  │
┌─────────────────▼───────────────────────┐
│      Infrastructure Layer                │
│  (DB Adapters, External Services, Repos) │
└─────────────────────────────────────────┘
```

## Implementation

### Ports (Interfaces)
- `CreateLoanUseCase` - Input port for loan creation
- `LoanRepository` - Output port for persistence
- `MinioStoragePort` - Output port for file storage

### Adapters
- **Input**: `LoanController` → REST endpoint
- **Input**: `LoanApplicationController` → REST endpoint  
- **Output**: `LoanRepositoryAdapter` → JPA + PostgreSQL
- **Output**: `MinioStorageAdapter` → S3-compatible storage

### Domain
- `Loan` - Aggregate root
- `LoanApplicationEntity` - Application entity
- `Payment` - Payment value object
- `AmortizationSchedule` - Schedule calculation logic

## Consequences

### Positive
✅ Business logic is completely independent of frameworks  
✅ Easy to add new adapters (GraphQL, gRPC, etc.)  
✅ Domain logic can be tested in isolation  
✅ Clear responsibility separation  

### Negative
⚠️ More files and interfaces than monolithic approach  
⚠️ Initial learning curve for new developers  
⚠️ Requires discipline to maintain boundaries  

## Related Decisions

- ADR-002: Technology Stack Selection
- ADR-003: Data Model Design

## References

- [Hexagonal Architecture by Alistair Cockburn](https://alistair.cockburn.us/hexagonal-architecture/)
- [Ports & Adapters Pattern](https://en.wikipedia.org/wiki/Hexagonal_architecture)
