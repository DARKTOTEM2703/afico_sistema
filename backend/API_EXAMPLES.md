# Afico Core - API Usage Examples

## Base URL
```
http://localhost:8080/afico-core/api/v1
```

---

## 1. CREATE LOAN (RN-01: Sunday Exclusion)

### Request
```bash
curl -X POST http://localhost:8080/afico-core/api/v1/loans \
  -H "Content-Type: application/json" \
  -d '{
    "clientId": 1,
    "principalAmount": 10000.00,
    "interestRate": 12.50,
    "frequency": "DAILY",
    "numberOfInstallments": 30,
    "startDate": "2026-01-20"
  }'
```

### Response
```json
{
  "id": 1,
  "clientId": 1,
  "principalAmount": 10000.00,
  "approvedAmount": 10000.00,
  "interestRate": 12.50,
  "frequency": "DAILY",
  "numberOfInstallments": 30,
  "startDate": "2026-01-20",
  "endDate": "2026-02-24",
  "status": "ACTIVE",
  "totalPaid": 0.00,
  "outstandingBalance": 10000.00,
  "previousLoanId": null,
  "rolloverBalance": null,
  "rolloverDate": null,
  "schedule": [
    {
      "id": 1,
      "loanId": 1,
      "installmentNumber": 1,
      "dueDate": "2026-01-21",  // Monday (Skipped Sunday)
      "principalAmount": 333.33,
      "interestAmount": 103.50,
      "totalAmount": 436.83,
      "paidAmount": 0.00,
      "status": "PENDING",
      "paymentDate": null
    },
    {
      "id": 2,
      "loanId": 1,
      "installmentNumber": 2,
      "dueDate": "2026-01-22",  // Tuesday
      "principalAmount": 333.33,
      "interestAmount": 103.50,
      "totalAmount": 436.83,
      "paidAmount": 0.00,
      "status": "PENDING",
      "paymentDate": null
    },
    // ... 30 installments total, NO SUNDAYS
  ],
  "createdDate": "2026-01-20"
}
```

### RN-01 Implementation Details

**Schedule Generation Logic:**
```java
// In LoanService.generateAmortizationSchedule()
if ("DAILY".equals(loan.getFrequency())) {
    currentDate = skipSundays(currentDate);  // Skip if Sunday
    currentDate = currentDate.plusDays(1);  // Add 1 day
}

// In LoanService.skipSundays()
while (date.getDayOfWeek() == DayOfWeek.SUNDAY) {
    date = date.plusDays(1);  // Keep adding 1 day until not Sunday
}
```

**Example:**
```
20 Jan 2026 = Monday (Start)
  Day 1 due: 21 Jan (Tuesday)
  Day 2 due: 22 Jan (Wednesday)
  Day 3 due: 23 Jan (Thursday)
  Day 4 due: 24 Jan (Friday)
  Day 5 due: 25 Jan (Saturday)
  SKIP 26 Jan (Sunday) ← RN-01
  Day 6 due: 27 Jan (Monday)
  Day 7 due: 28 Jan (Tuesday)
  ...
  Day 30 due: 24 Feb (Monday)
```

---

## 2. PROCESS PAYMENT (RF-06: GPS Audit Trail)

### Request with GPS Coordinates
```bash
curl -X POST http://localhost:8080/afico-core/api/v1/loans/1/payments \
  -H "Content-Type: application/json" \
  -d '{
    "amount": 500.00,
    "paymentMethod": "TRANSFER",
    "gpsLat": -34.9011,
    "gpsLng": -56.1645
  }'
```

### Response
```json
{
  "id": 1,
  "loanId": 1,
  "amount": 500.00,
  "paymentDate": "2026-01-20T15:30:45.123456",
  "paymentMethod": "TRANSFER",
  "status": "COMPLETED",
  "description": null,
  "gpsLat": -34.9011,
  "gpsLng": -56.1645,
  "createdAt": "2026-01-20T15:30:45.123456",
  "createdBy": null,
  "updatedAt": null
}
```

### RF-06 Implementation Details

**Payment Model:**
```java
// Domain Model (Payment.java)
private Double gpsLat;    // Latitude from payment location
private Double gpsLng;    // Longitude from payment location
```

**Database Storage:**
```sql
INSERT INTO payments (
  loan_id, amount, payment_method, status, 
  gps_lat, gps_lng,  -- RF-06 GPS coordinates
  created_at, created_by
) VALUES (
  1, 500.00, 'TRANSFER', 'COMPLETED',
  -34.9011, -56.1645,
  '2026-01-20T15:30:45', 'user_123'
);
```

**Validation (RF-06):**
```java
// In PaymentService.validatePayment()
if (payment.getGpsLat() == null || payment.getGpsLng() == null) {
    return false;  // GPS coordinates REQUIRED for audit trail
}
return payment.getAmount().compareTo(BigDecimal.ZERO) > 0;
```

### GPS Coordinates Reference (Examples)

| Location | Latitude | Longitude | Comment |
|----------|----------|-----------|---------|
| Montevideo, UY | -34.9011 | -56.1645 | Downtown |
| Buenos Aires, AR | -34.6037 | -58.3816 | Centro |
| Asunción, PY | -25.2637 | -57.5759 | Centro |
| Santiago, CL | -33.4489 | -70.6693 | Downtown |

---

## 3. REFINANCE LOAN (RN-03: Rollover)

### Request
```bash
curl -X POST http://localhost:8080/afico-core/api/v1/loans/1/refinance \
  -H "Content-Type: application/json"
```

### Response
```json
{
  "id": 2,
  "clientId": 1,
  "principalAmount": 9500.00,
  "approvedAmount": 9500.00,
  "interestRate": 12.50,
  "frequency": "DAILY",
  "numberOfInstallments": 30,
  "startDate": "2026-01-20",
  "endDate": "2026-02-24",
  "status": "ACTIVE",
  "totalPaid": 0.00,
  "outstandingBalance": 9500.00,
  "previousLoanId": 1,
  "rolloverBalance": 9500.00,
  "rolloverDate": "2026-01-20",
  "createdDate": "2026-01-20"
}
```

### RN-03 Implementation Details

**Before Refinancing:**
```json
Loan #1 (Original)
{
  "id": 1,
  "principalAmount": 10000.00,
  "status": "ACTIVE",
  "totalPaid": 500.00,
  "outstandingBalance": 9500.00,
  "previousLoanId": null
}
```

**After Refinancing:**
```json
Loan #1 (Updated)
{
  "id": 1,
  "status": "ROLLED_OVER",  // Changed from ACTIVE
  "totalPaid": 500.00,
  "outstandingBalance": 9500.00
}

Loan #2 (New - Created from Refinancing)
{
  "id": 2,
  "principalAmount": 9500.00,  // Outstanding balance from Loan #1
  "previousLoanId": 1,          // Links to original loan
  "rolloverBalance": 9500.00,   // Amount carried forward
  "rolloverDate": "2026-01-20", // Refinancing date
  "status": "ACTIVE"            // New loan is active
}
```

**Refinancing Logic (RN-03):**
```java
// In LoanService.handleLoanRefinancing()
Loan newLoan = new Loan(
    previousLoan.getClientId(),
    outstandingBalance,           // New principal = old outstanding
    newInterestRate,
    newFrequency,
    newNumberOfInstallments,
    LocalDate.now()
);

newLoan.setPreviousLoanId(previousLoan.getId());    // Link to original
newLoan.setRolloverBalance(outstandingBalance);     // Balance transferred
newLoan.setRolloverDate(LocalDate.now());           // When refinanced

// Original loan status updated to ROLLED_OVER
previousLoan.setStatus("ROLLED_OVER");
```

---

## 4. GET LOAN DETAILS

### Request
```bash
curl -X GET http://localhost:8080/afico-core/api/v1/loans/1 \
  -H "Authorization: Bearer {token}"
```

### Response
```json
{
  "id": 1,
  "clientId": 1,
  "principalAmount": 10000.00,
  "approvedAmount": 10000.00,
  "interestRate": 12.50,
  "frequency": "DAILY",
  "numberOfInstallments": 30,
  "startDate": "2026-01-20",
  "endDate": "2026-02-24",
  "status": "ACTIVE",
  "totalPaid": 500.00,
  "outstandingBalance": 9500.00,
  "schedule": [...],
  "createdDate": "2026-01-20"
}
```

---

## 5. PAYMENT HISTORY

### Request
```bash
curl -X GET http://localhost:8080/afico-core/api/v1/loans/1/payments \
  -H "Authorization: Bearer {token}"
```

### Response
```json
[
  {
    "id": 1,
    "loanId": 1,
    "amount": 500.00,
    "paymentDate": "2026-01-20T15:30:45",
    "paymentMethod": "TRANSFER",
    "status": "COMPLETED",
    "gpsLat": -34.9011,
    "gpsLng": -56.1645,
    "createdAt": "2026-01-20T15:30:45"
  },
  {
    "id": 2,
    "loanId": 1,
    "amount": 450.00,
    "paymentDate": "2026-01-21T10:15:30",
    "paymentMethod": "CHECK",
    "status": "COMPLETED",
    "gpsLat": -34.9015,
    "gpsLng": -56.1640,
    "createdAt": "2026-01-21T10:15:30"
  }
]
```

---

## Error Responses

### 400 Bad Request - Missing GPS (RF-06)
```json
{
  "error": "PAYMENT_VALIDATION_FAILED",
  "message": "GPS coordinates are required for payment audit trail (RF-06)",
  "code": 400
}
```

### 404 Not Found
```json
{
  "error": "LOAN_NOT_FOUND",
  "message": "Loan with ID 999 not found",
  "code": 404
}
```

### 409 Conflict - Invalid State (RN-03)
```json
{
  "error": "REFINANCING_NOT_ELIGIBLE",
  "message": "Loan must be ACTIVE to refinance (current status: PAID_OFF)",
  "code": 409
}
```

---

## Database Query Examples

### RN-01: View Loan Schedule (No Sundays)
```sql
SELECT * FROM amortization_schedules 
WHERE loan_id = 1 
ORDER BY installment_number;

-- Result: 30 rows, all due dates are weekdays (Mon-Sat)
```

### RN-03: View Refinancing Chain
```sql
-- Find all loans in a refinancing chain
WITH RECURSIVE loan_chain AS (
  SELECT id, previous_loan_id, status, created_date
  FROM loans
  WHERE id = 1
  
  UNION ALL
  
  SELECT l.id, l.previous_loan_id, l.status, l.created_date
  FROM loans l
  JOIN loan_chain lc ON l.previous_loan_id = lc.id
)
SELECT * FROM loan_chain;

-- Result:
-- id=1, previous_loan_id=NULL, status=ROLLED_OVER
-- id=2, previous_loan_id=1, status=ROLLED_OVER
-- id=3, previous_loan_id=2, status=ACTIVE
```

### RF-06: Query Payments by GPS Location
```sql
-- Find all payments made within a geographic area
SELECT id, amount, gps_lat, gps_lng, payment_date
FROM payments
WHERE gps_lat BETWEEN -34.91 AND -34.90
  AND gps_lng BETWEEN -56.17 AND -56.16
  AND payment_date >= '2026-01-01'
ORDER BY payment_date DESC;
```

---

## Testing with cURL

### Full Workflow Test

1. **Create a loan (RN-01: Daily with no Sundays)**
```bash
LOAN=$(curl -s -X POST http://localhost:8080/afico-core/api/v1/loans \
  -H "Content-Type: application/json" \
  -d '{
    "clientId": 1,
    "principalAmount": 10000.00,
    "interestRate": 12.50,
    "frequency": "DAILY",
    "numberOfInstallments": 30,
    "startDate": "2026-01-20"
  }' | jq '.id')

echo "Created Loan ID: $LOAN"
```

2. **Process a payment (RF-06: With GPS)**
```bash
curl -X POST http://localhost:8080/afico-core/api/v1/loans/$LOAN/payments \
  -H "Content-Type: application/json" \
  -d '{
    "amount": 500.00,
    "paymentMethod": "TRANSFER",
    "gpsLat": -34.9011,
    "gpsLng": -56.1645
  }'
```

3. **Refinance the loan (RN-03: Rollover)**
```bash
REFINANCED=$(curl -s -X POST http://localhost:8080/afico-core/api/v1/loans/$LOAN/refinance \
  -H "Content-Type: application/json" | jq '.id')

echo "Refinanced into Loan ID: $REFINANCED"
```

4. **Check refinanced loan**
```bash
curl -X GET http://localhost:8080/afico-core/api/v1/loans/$REFINANCED
```

---

## Postman Collection

### Environment Variables
```json
{
  "baseUrl": "http://localhost:8080/afico-core/api/v1",
  "clientId": 1,
  "loanId": 1
}
```

### Requests
```
📁 Afico Core Banking
  ├─ 📄 POST Create Loan (RN-01)
  ├─ 📄 GET Loan Details
  ├─ 📄 POST Process Payment (RF-06)
  ├─ 📄 GET Payment History
  └─ 📄 POST Refinance Loan (RN-03)
```

---

**Last Updated:** January 20, 2026
