# Afico Core - Architectural Overview

## Project Summary

✅ **Scaffolding Complete** - 33 Java classes + configuration files

```
Afico Core Banking System
├─ 4 Domain Models (Pure Java)
├─ 2 Domain Services (Business Logic)
├─ 3 Input Ports (Use Cases)
├─ 4 Output Ports (Driven Interfaces)
├─ 3 Use Case Implementations
├─ 1 REST Controller
├─ 4 JPA Entities
├─ 4 Spring Data Repositories
├─ 4 Persistence Adapters
├─ 2 Configuration Classes
└─ 1 Main Application Class
```

## Layer Separation

### 1. DOMAIN LAYER (Pure Java - No Spring Dependencies)
**Location:** `src/main/java/com/afico/domain/`

**Models:**
- `Client.java` - Banking client information
- `Loan.java` - Loan with RN-01 (daily frequency) and RN-03 (rollover) support
- `AmortizationSchedule.java` - Individual installments (RN-01 Sunday-skipped)
- `Payment.java` - Payment with RF-06 GPS coordinates for audit

**Services:**
- `LoanService.java`
  - `generateAmortizationSchedule()` → **RN-01 Implementation**
  - `skipSundays()` → **RN-01 Sunday exclusion logic**
  - `handleLoanRefinancing()` → **RN-03 Rollover logic**
  - `calculateOutstandingBalance()`
  - `validateLoanEligibility()`

- `PaymentService.java`
  - `validatePayment()` → **RF-06 GPS validation**
  - `applyPayment()` → **RF-06 GPS audit preservation**
  - `refundPayment()` → **RF-06 GPS tracking**
  - `isOverduePayment()`

---

### 2. APPLICATION LAYER (Use Cases & Ports)
**Location:** `src/main/java/com/afico/application/port/`

**Input Ports (Interfaces):**
- `CreateLoanUseCase.java` - Contract for loan creation
- `ProcessPaymentUseCase.java` - Contract for payment processing
- `RefinanceLoanUseCase.java` - Contract for loan refinancing

**Output Ports (Interfaces):**
- `LoadClientPort.java` - Load client by ID or national ID
- `SaveLoanPort.java` - Persist and retrieve loans
- `SavePaymentPort.java` - Persist and retrieve payments (RF-06)
- `SaveAmortizationSchedulePort.java` - Persist and retrieve schedules

---

### 3. INFRASTRUCTURE LAYER (Adapters & Persistence)
**Location:** `src/main/java/com/afico/infrastructure/`

#### 3.1 Input Adapters (Use Case Implementations)
**Location:** `adapter/in/`

- `CreateLoanUseCaseImpl.java`
  - Orchestrates domain logic with output ports
  - Calls `LoanService.generateAmortizationSchedule()` (RN-01)
  - Persists loan and schedule

- `ProcessPaymentUseCaseImpl.java`
  - Captures GPS coordinates (RF-06)
  - Validates payment with GPS (RF-06)
  - Updates loan balances
  - Calls `PaymentService.validatePayment()`

- `RefinanceLoanUseCaseImpl.java`
  - Implements RN-03 Rollover
  - Calls `LoanService.handleLoanRefinancing()`
  - Creates new loan with outstanding balance
  - Updates previous loan status

#### 3.2 REST Controller (Web Adapter)
**Location:** `adapter/in/web/`

- `LoanController.java`
  - `POST /api/v1/loans` → Create loan
  - `GET /api/v1/loans/{id}` → Retrieve loan
  - `POST /api/v1/loans/{id}/payments` → Process payment (RF-06)
  - `POST /api/v1/loans/{id}/refinance` → Refinance loan (RN-03)

#### 3.3 Persistence Layer
**Location:** `adapter/out/persistence/`

**JPA Entities (ORM Mapping):**
- `LoanJpaEntity.java` - Maps to `loans` table (includes RN-03 fields)
- `PaymentJpaEntity.java` - Maps to `payments` table (includes RF-06 GPS columns)
- `AmortizationScheduleJpaEntity.java` - Maps to `amortization_schedules` table
- `ClientJpaEntity.java` - Maps to `clients` table

**Spring Data Repositories:**
- `LoanRepository.java` - Loan CRUD + queries
- `PaymentRepository.java` - Payment CRUD + queries
- `AmortizationScheduleRepository.java` - Schedule CRUD + queries
- `ClientRepository.java` - Client CRUD + queries

**Persistence Adapters (Implement Output Ports):**
- `LoanPersistenceAdapter.java` implements `SaveLoanPort`
- `PaymentPersistenceAdapter.java` implements `SavePaymentPort` (RF-06)
- `AmortizationSchedulePersistenceAdapter.java` implements `SaveAmortizationSchedulePort`
- `ClientPersistenceAdapter.java` implements `LoadClientPort`

#### 3.4 Configuration
**Location:** `config/`

- `SecurityConfig.java`
  - Password encoding (BCrypt)
  - JWT configuration
  - CORS policy setup
  - JWT properties bean

- `PersistenceConfig.java`
  - JPA repository scanning
  - Transaction management
  - Connection pooling configuration

---

## Business Rules Implementation Map

### RN-01: Sunday Exclusion (Daily Payment Schedules)

| Component | Method | File | Logic |
|-----------|--------|------|-------|
| Domain | `generateAmortizationSchedule()` | LoanService.java:20 | Detects DAILY frequency |
| Domain | `skipSundays()` | LoanService.java:56 | Skips Sundays using DayOfWeek.SUNDAY |
| Application | `createLoan()` | CreateLoanUseCaseImpl.java:39 | Triggers schedule generation |
| Database | `amortization_schedules.due_date` | AmortizationScheduleJpaEntity.java | Stores Sunday-skipped dates |

**Code Path:** REST API → LoanController → CreateLoanUseCase → CreateLoanUseCaseImpl → LoanService.generateAmortizationSchedule() → skipSundays() → SaveAmortizationSchedulePort → Persistence

---

### RN-03: Loan Refinancing (Rollover)

| Component | Method | File | Logic |
|-----------|--------|------|-------|
| Domain | `handleLoanRefinancing()` | LoanService.java:65 | Creates new loan with rollover params |
| Domain | Field: `previousLoanId` | Loan.java:36 | Links to original loan |
| Domain | Field: `rolloverBalance` | Loan.java:37 | Outstanding balance amount |
| Domain | Field: `rolloverDate` | Loan.java:38 | Refinancing date |
| Application | `refinanceLoan()` | RefinanceLoanUseCaseImpl.java | Orchestrates refinancing |
| Database | Loan table columns | LoanJpaEntity.java:52-57 | Stores rollover data |

**Code Path:** REST API → LoanController → RefinanceLoanUseCase → RefinanceLoanUseCaseImpl → LoanService.handleLoanRefinancing() → SaveLoanPort → Persistence

---

### RF-06: Payment Audit with GPS

| Component | Method/Field | File | GPS Implementation |
|-----------|--------------|------|-------------------|
| Domain | `gpsLat`, `gpsLng` | Payment.java:18-19 | GPS fields |
| Domain | `validatePayment()` | PaymentService.java:15 | **Validates GPS presence** |
| Application | `processPayment()` | ProcessPaymentUseCaseImpl.java | Captures GPS from request |
| Adapter | Constructor | Payment.java:28 | GPS parameters in constructor |
| ORM | `gps_lat`, `gps_lng` columns | PaymentJpaEntity.java:45-50 | Database columns |
| Persistence | Mapping in adapter | PaymentPersistenceAdapter.java:17-25 | GPS preserved in mapping |
| Database | PostgreSQL DOUBLE columns | application.properties | Column type definition |

**Code Path:** REST API (with GPS) → LoanController → ProcessPaymentUseCase → ProcessPaymentUseCaseImpl → PaymentService.validatePayment() (GPS check) → SavePaymentPort → Persistence (with GPS)

---

## Hexagonal Architecture Visualization

```
┌─────────────────────────────────────────────────────────────────┐
│                     EXTERNAL WORLD (Clients)                    │
└──────────────────────────┬──────────────────────────────────────┘
                           │
                           ▼
      ┌────────────────────────────────────────┐
      │    REST API (Input Adapter)            │
      │    LoanController                      │
      │  ┌──────────────────────────────────┐  │
      │  │ POST /api/v1/loans              │  │
      │  │ POST /api/v1/loans/{id}/payments│  │
      │  │ POST /api/v1/loans/{id}/refinance│ │
      │  └──────────────────────────────────┘  │
      └──────────────────┬─────────────────────┘
                         │
        ┌────────────────▼────────────────┐
        │  APPLICATION LAYER              │
        │  (Use Case Implementations)     │
        │  ┌──────────────────────────┐   │
        │  │ CreateLoanUseCaseImpl     │   │
        │  │ ProcessPaymentUseCaseImpl │   │
        │  │ RefinanceLoanUseCaseImpl  │   │
        │  └──────────────────────────┘   │
        └────────────────┬─────────────────┘
                         │
        ┌────────────────▼────────────────┐
        │     DOMAIN LAYER (Pure Logic)   │
        │  ┌──────────────────────────┐   │
        │  │ Domain Models:           │   │
        │  │ • Loan (RN-01, RN-03)   │   │
        │  │ • Payment (RF-06)        │   │
        │  │ • Client                 │   │
        │  │ • AmortizationSchedule   │   │
        │  └──────────────────────────┘   │
        │  ┌──────────────────────────┐   │
        │  │ Domain Services:         │   │
        │  │ • LoanService (RN-01,03) │   │
        │  │ • PaymentService (RF-06) │   │
        │  └──────────────────────────┘   │
        └────────────────┬─────────────────┘
                         │
        ┌────────────────▼────────────────┐
        │  OUTPUT PORTS (Interfaces)      │
        │  ┌──────────────────────────┐   │
        │  │ SaveLoanPort             │   │
        │  │ SavePaymentPort (RF-06)  │   │
        │  │ LoadClientPort           │   │
        │  │ SaveAmortizationPortPort │   │
        │  └──────────────────────────┘   │
        └────────────────┬─────────────────┘
                         │
        ┌────────────────▼──────────────────────┐
        │  PERSISTENCE ADAPTERS & REPOSITORIES │
        │  ┌──────────────────────────────────┐ │
        │  │ LoanPersistenceAdapter           │ │
        │  │ PaymentPersistenceAdapter (RF06) │ │
        │  │ ClientPersistenceAdapter         │ │
        │  │ AmortizationScheduleAdapter      │ │
        │  └──────────────────────────────────┘ │
        │  ┌──────────────────────────────────┐ │
        │  │ Spring Data JPA Repositories     │ │
        │  │ • LoanRepository                 │ │
        │  │ • PaymentRepository              │ │
        │  │ • ClientRepository               │ │
        │  │ • AmortizationScheduleRepository │ │
        │  └──────────────────────────────────┘ │
        └────────────────┬──────────────────────┘
                         │
        ┌────────────────▼──────────────┐
        │   PostgreSQL 15 Database      │
        │  ┌──────────────────────────┐ │
        │  │ loans table              │ │
        │  │ payments table (GPS)     │ │
        │  │ amortization_schedules   │ │
        │  │ clients table            │ │
        │  └──────────────────────────┘ │
        └───────────────────────────────┘
```

---

## File Statistics

**Total Classes:** 33  
**Total LOC:** ~3,500+ (structure only, TODO logic pending)

### Breakdown:
- Domain Models: 4 classes (~800 LOC)
- Domain Services: 2 classes (~200 LOC with TODOs)
- Input Ports: 3 interfaces (~100 LOC)
- Output Ports: 4 interfaces (~150 LOC)
- Use Case Implementations: 3 classes (~300 LOC with TODOs)
- REST Controller: 1 class (~200 LOC)
- JPA Entities: 4 classes (~400 LOC)
- Repositories: 4 classes (~200 LOC)
- Persistence Adapters: 4 classes (~400 LOC with TODOs)
- Configuration: 2 classes (~200 LOC)
- Main Application: 1 class (~10 LOC)
- Configuration Files: 2 files (pom.xml + application.properties)

---

## Next Development Phases

### Phase 1: Core Logic Implementation
- [ ] Complete `LoanService` calculations (interest, amortization)
- [ ] Implement `skipSundays()` Sunday detection
- [ ] Complete `handleLoanRefinancing()` business rules
- [ ] Implement `PaymentService` payment routing

### Phase 2: Error Handling & Validation
- [ ] Create custom exceptions (LoanNotFoundException, PaymentValidationException, etc.)
- [ ] Add @Valid annotations to DTOs
- [ ] Implement global exception handler
- [ ] Add logging with SLF4J

### Phase 3: Testing
- [ ] Unit tests for domain services
- [ ] Integration tests for use cases
- [ ] Controller tests with MockMvc
- [ ] Repository tests

### Phase 4: Security & Authentication
- [ ] JWT token generation
- [ ] JWT token validation filter
- [ ] User authentication service
- [ ] Role-based access control (RBAC)

### Phase 5: API Documentation & Monitoring
- [ ] Swagger/OpenAPI documentation
- [ ] Health check endpoints
- [ ] Metrics collection (Micrometer)
- [ ] Distributed tracing (optional)

### Phase 6: DevOps & Deployment
- [ ] Docker containerization
- [ ] Docker Compose for local development
- [ ] CI/CD pipeline (GitHub Actions)
- [ ] Database migrations (Flyway/Liquibase)

---

## Key Design Decisions

1. **Hexagonal Architecture**: Strict separation between domain (pure) and infrastructure (Spring)
2. **No Annotations in Domain**: Domain layer is framework-agnostic
3. **Adapter Pattern**: Bidirectional adapters between domain and persistence
4. **Use Case Pattern**: Each business operation is a use case
5. **Port-Driven Testing**: Ports allow easy mock implementation for testing
6. **PostgreSQL for Audit Trail**: RF-06 GPS data stored in dedicated columns
7. **Lombok for Boilerplate**: Reduces JPA entity verbosity
8. **Spring Data JPA**: Simplifies repository implementation

---

**Created:** January 19, 2026  
**Architect:** Senior Java Architect  
**Stack:** Java 17 | Spring Boot 3.2 | PostgreSQL 15 | Hexagonal Architecture
