# Afico Core Banking System

**Status:** Scaffolding Complete  
**Version:** 1.0.0-SNAPSHOT  
**Architecture:** Hexagonal (Ports & Adapters)  
**Stack:** Java 17 | Spring Boot 3.2 | Maven | PostgreSQL 15 | Lombok

## Project Overview

Afico Core is a banking system built on the Hexagonal Architecture pattern, strictly separating domain logic from infrastructure concerns. The system implements key business rules from SRS v2.2:

- **RN-01**: Sunday Exclusion - DAILY payment frequencies skip Sundays
- **RN-03**: Loan Refinancing (Rollover) - Support for closing and rolling over loans
- **RF-06**: Payment Audit Trail - GPS coordinates captured for all payments

## Folder Structure

```
backend/
├── pom.xml                                 # Maven configuration
├── src/
│   ├── main/
│   │   ├── java/com/afico/
│   │   │   ├── AficoCoreApplication.java   # Spring Boot entry point
│   │   │   │
│   │   │   ├── domain/                     # PURE DOMAIN LAYER (No Spring)
│   │   │   │   ├── model/
│   │   │   │   │   ├── Client.java         # Client entity
│   │   │   │   │   ├── Loan.java           # Loan entity (RN-01, RN-03)
│   │   │   │   │   ├── AmortizationSchedule.java  # Schedule installments
│   │   │   │   │   └── Payment.java        # Payment (RF-06 with GPS)
│   │   │   │   │
│   │   │   │   └── service/
│   │   │   │       ├── LoanService.java    # Business logic
│   │   │   │       │   └── generateAmortizationSchedule() [RN-01]
│   │   │   │       │   └── handleLoanRefinancing() [RN-03]
│   │   │   │       │   └── skipSundays() [RN-01]
│   │   │   │       │
│   │   │   │       └── PaymentService.java # Payment logic
│   │   │   │           └── validatePayment() [RF-06 GPS check]
│   │   │   │
│   │   │   ├── application/                # APPLICATION LAYER
│   │   │   │   └── port/
│   │   │   │       ├── in/                 # Input Ports (Use Cases)
│   │   │   │       │   ├── CreateLoanUseCase.java
│   │   │   │       │   ├── ProcessPaymentUseCase.java
│   │   │   │       │   └── RefinanceLoanUseCase.java
│   │   │   │       │
│   │   │   │       └── out/                # Output Ports (Driven Interfaces)
│   │   │   │           ├── LoadClientPort.java
│   │   │   │           ├── SaveLoanPort.java
│   │   │   │           ├── SavePaymentPort.java [RF-06]
│   │   │   │           └── SaveAmortizationSchedulePort.java
│   │   │   │
│   │   │   └── infrastructure/             # INFRASTRUCTURE LAYER
│   │   │       ├── adapter/
│   │   │       │   ├── in/web/
│   │   │       │   │   └── LoanController.java     # REST API endpoints
│   │   │       │   │       └── POST /api/v1/loans
│   │   │       │   │       └── POST /api/v1/loans/{id}/payments
│   │   │       │   │       └── POST /api/v1/loans/{id}/refinance
│   │   │       │   │
│   │   │       │   ├── in/                 # Use Case Implementations
│   │   │       │   │   ├── CreateLoanUseCaseImpl.java
│   │   │       │   │   ├── ProcessPaymentUseCaseImpl.java [RF-06]
│   │   │       │   │   └── RefinanceLoanUseCaseImpl.java
│   │   │       │   │
│   │   │       │   └── out/persistence/    # JPA Adapters & Repositories
│   │   │       │       ├── LoanJpaEntity.java
│   │   │       │       ├── PaymentJpaEntity.java [RF-06 GPS columns]
│   │   │       │       ├── AmortizationScheduleJpaEntity.java
│   │   │       │       ├── ClientJpaEntity.java
│   │   │       │       ├── LoanRepository.java (Spring Data)
│   │   │       │       ├── PaymentRepository.java
│   │   │       │       ├── AmortizationScheduleRepository.java
│   │   │       │       ├── ClientRepository.java
│   │   │       │       ├── LoanPersistenceAdapter.java
│   │   │       │       ├── PaymentPersistenceAdapter.java [RF-06]
│   │   │       │       ├── ClientPersistenceAdapter.java
│   │   │       │       └── AmortizationSchedulePersistenceAdapter.java
│   │   │       │
│   │   │       └── config/                 # Configuration
│   │   │           ├── SecurityConfig.java # JWT, CORS, Password Encoding
│   │   │           └── PersistenceConfig.java # JPA & Transactions
│   │   │
│   │   └── resources/
│   │       └── application.properties      # Spring configuration
│   │
│   └── test/                               # Test suite (future)
│
└── README.md
```

## Core Entities

### Domain Models (Pure Java - No Annotations)

#### Client
- Core client information
- National ID, email, phone, address
- No dependencies on Spring or persistence

#### Loan
- **RN-01**: Frequency field (DAILY, WEEKLY, MONTHLY)
- **RN-03**: Rollover support fields
  - `previousLoanId`: Reference to refinanced loan
  - `rolloverBalance`: Balance carried forward
  - `rolloverDate`: When refinancing occurred
- Status tracking (ACTIVE, PAID_OFF, DEFAULTED, ROLLED_OVER, CLOSED)

#### AmortizationSchedule
- Individual installment representation
- Due dates, amounts (principal + interest)
- Payment tracking and status

#### Payment
- **RF-06**: GPS coordinates (gpsLat, gpsLng) for audit trail
- Payment method, status, description
- Timestamps for audit purposes

### Application Ports

#### Input Ports (Use Cases)
- `CreateLoanUseCase` → Loan creation with RN-01 schedule generation
- `ProcessPaymentUseCase` → Payment processing with RF-06 GPS capture
- `RefinanceLoanUseCase` → RN-03 Refinancing orchestration

#### Output Ports
- `LoadClientPort` → Client data retrieval
- `SaveLoanPort` → Loan persistence
- `SavePaymentPort` → Payment persistence with RF-06 support
- `SaveAmortizationSchedulePort` → Schedule persistence

## Business Rules Implementation

### RN-01: Sunday Exclusion (Daily Schedules)
**File:** [LoanService.java](src/main/java/com/afico/domain/service/LoanService.java#L20)

```java
public List<AmortizationSchedule> generateAmortizationSchedule(Loan loan) {
    // For DAILY frequency: skip Sundays entirely
    if ("DAILY".equals(loan.getFrequency())) {
        currentDate = skipSundays(currentDate);
        currentDate = currentDate.plusDays(1);
    }
    // TODO: Complete calculation logic
}

private LocalDate skipSundays(LocalDate date) {
    while (date.getDayOfWeek() == DayOfWeek.SUNDAY) {
        date = date.plusDays(1);
    }
    return date;
}
```

### RN-03: Loan Refinancing (Rollover)
**File:** [LoanService.java](src/main/java/com/afico/domain/service/LoanService.java#L65)

```java
public Loan handleLoanRefinancing(Loan previousLoan, BigDecimal outstandingBalance,
                                  String newFrequency, int newNumberOfInstallments,
                                  BigDecimal newInterestRate) {
    Loan newLoan = new Loan(
        previousLoan.getClientId(),
        outstandingBalance,
        newInterestRate,
        newFrequency,
        newNumberOfInstallments,
        LocalDate.now()
    );
    
    newLoan.setPreviousLoanId(previousLoan.getId());
    newLoan.setRolloverBalance(outstandingBalance);
    newLoan.setRolloverDate(LocalDate.now());
    // TODO: Update previous loan status to ROLLED_OVER
    return newLoan;
}
```

### RF-06: Payment Audit with GPS
**Files:** 
- [Payment.java](src/main/java/com/afico/domain/model/Payment.java#L19)
- [PaymentJpaEntity.java](src/main/java/com/afico/infrastructure/adapter/out/persistence/PaymentJpaEntity.java#L47)
- [PaymentPersistenceAdapter.java](src/main/java/com/afico/infrastructure/adapter/out/persistence/PaymentPersistenceAdapter.java#L17)

```java
// Domain Model
private Double gpsLat;
private Double gpsLng;

// Database Column
@Column(name = "gps_lat")
private Double gpsLat;

@Column(name = "gps_lng")
private Double gpsLng;

// Validation
public boolean validatePayment(Payment payment) {
    if (payment.getGpsLat() == null || payment.getGpsLng() == null) {
        return false; // GPS coordinates required for audit
    }
    return payment.getAmount().compareTo(BigDecimal.ZERO) > 0;
}
```

## API Endpoints

### Loan Creation
```
POST /api/v1/loans
Content-Type: application/json

{
  "clientId": 1,
  "principalAmount": 10000.00,
  "interestRate": 12.50,
  "frequency": "DAILY",
  "numberOfInstallments": 30,
  "startDate": "2026-01-20"
}

Response: 201 Created
{
  "id": 1,
  "clientId": 1,
  "principalAmount": 10000.00,
  "status": "ACTIVE",
  "schedule": [...]  // RN-01: Sunday-skipped schedule
}
```

### Payment Processing (RF-06)
```
POST /api/v1/loans/1/payments
Content-Type: application/json

{
  "amount": 500.00,
  "paymentMethod": "TRANSFER",
  "gpsLat": -34.9011,
  "gpsLng": -56.1645
}

Response: 201 Created
{
  "id": 1,
  "loanId": 1,
  "amount": 500.00,
  "status": "COMPLETED",
  "gpsLat": -34.9011,
  "gpsLng": -56.1645
}
```

### Loan Refinancing (RN-03)
```
POST /api/v1/loans/1/refinance
Response: 201 Created
{
  "id": 2,
  "clientId": 1,
  "principalAmount": 9500.00,  // Outstanding balance
  "previousLoanId": 1,
  "rolloverBalance": 9500.00,
  "rolloverDate": "2026-01-20",
  "status": "ACTIVE"
}
```

## Database Schema

### PostgreSQL 15 Tables (Auto-generated)

**loans** table
```sql
CREATE TABLE loans (
  id BIGSERIAL PRIMARY KEY,
  client_id BIGINT NOT NULL,
  principal_amount DECIMAL(19,2),
  approved_amount DECIMAL(19,2),
  interest_rate DECIMAL(5,2),
  frequency VARCHAR(20),      -- DAILY, WEEKLY, MONTHLY
  number_of_installments INT,
  start_date DATE,
  end_date DATE,
  status VARCHAR(20),         -- ACTIVE, PAID_OFF, DEFAULTED, ROLLED_OVER, CLOSED
  total_paid DECIMAL(19,2),
  outstanding_balance DECIMAL(19,2),
  previous_loan_id BIGINT,    -- RN-03 Rollover reference
  rollover_balance DECIMAL(19,2),
  rollover_date DATE,
  created_date DATE,
  version BIGINT,
  FOREIGN KEY (client_id) REFERENCES clients(id)
);

CREATE TABLE payments (
  id BIGSERIAL PRIMARY KEY,
  loan_id BIGINT NOT NULL,
  amount DECIMAL(19,2),
  payment_date TIMESTAMP,
  payment_method VARCHAR(50),
  status VARCHAR(20),
  description TEXT,
  gps_lat DOUBLE PRECISION,   -- RF-06 Audit
  gps_lng DOUBLE PRECISION,   -- RF-06 Audit
  created_at TIMESTAMP,
  created_by VARCHAR(255),
  updated_at TIMESTAMP,
  version BIGINT,
  FOREIGN KEY (loan_id) REFERENCES loans(id)
);

CREATE TABLE amortization_schedules (
  id BIGSERIAL PRIMARY KEY,
  loan_id BIGINT NOT NULL,
  installment_number INT,
  due_date DATE,              -- RN-01 No Sundays for DAILY
  principal_amount DECIMAL(19,2),
  interest_amount DECIMAL(19,2),
  total_amount DECIMAL(19,2),
  paid_amount DECIMAL(19,2),
  status VARCHAR(20),
  payment_date DATE,
  created_date DATE,
  version BIGINT,
  FOREIGN KEY (loan_id) REFERENCES loans(id)
);

CREATE TABLE clients (
  id BIGSERIAL PRIMARY KEY,
  first_name VARCHAR(100),
  last_name VARCHAR(100),
  email VARCHAR(255) UNIQUE,
  phone_number VARCHAR(20),
  date_of_birth DATE,
  national_id VARCHAR(50) UNIQUE NOT NULL,
  address TEXT,
  created_date DATE,
  updated_date DATE,
  version BIGINT
);
```

## Configuration

### application.properties
Located at: `src/main/resources/application.properties`

Key settings:
- **Database**: PostgreSQL 15 (localhost:5432)
- **Server Port**: 8080
- **JWT Secret**: Configure in production (environment variable)
- **CORS Origins**: localhost:3000, localhost:5173
- **Feature Flags**:
  - `feature.loan.skip-sundays-daily=true` → RN-01
  - `feature.loan.refinancing-enabled=true` → RN-03
  - `feature.payment.gps-audit-enabled=true` → RF-06

## Architecture Principles

### Strict Hexagonal Architecture
1. **Domain Layer** (Pure Java)
   - No Spring annotations
   - Business logic only
   - Independence from frameworks

2. **Application Layer**
   - Use Cases (Input Ports)
   - Port interfaces
   - Orchestration logic

3. **Infrastructure Layer**
   - Controllers (REST)
   - Repositories (Spring Data JPA)
   - Adapters (Domain ↔ Persistence mapping)
   - Configuration

### Dependency Direction
```
Controllers → Use Cases → Domain Services
              ↓
           Output Ports → Persistence Adapters → Repositories
```

## Build & Run

### Prerequisites
- Java 17+
- Maven 3.8+
- PostgreSQL 15+

### Build
```bash
cd backend
mvn clean package
```

### Run
```bash
java -jar target/afico-core-banking-1.0.0-SNAPSHOT.jar
```

### Database Setup (PostgreSQL)
```sql
CREATE DATABASE afico_core_db;
GRANT ALL PRIVILEGES ON DATABASE afico_core_db TO postgres;
```

The schema will be auto-generated on first run with `spring.jpa.hibernate.ddl-auto=create`.

## Next Steps

1. **Implement TODO comments** in all service and adapter classes
2. **Add error handling** and custom exceptions
3. **Implement JWT authentication** in SecurityConfig
4. **Add validation annotations** to domain models
5. **Write unit and integration tests**
6. **Configure logging** (Logback/SLF4J)
7. **Add API documentation** (Swagger/OpenAPI)
8. **Setup CI/CD pipeline**

## SRS References

- **RN-01**: Sunday Exclusion Rule
- **RN-03**: Loan Refinancing/Rollover Rule
- **RF-06**: Payment Audit Trail with GPS

---

**Architect:** Senior Java Architect  
**Framework:** Hexagonal Architecture (Ports & Adapters)  
**Last Updated:** January 19, 2026
