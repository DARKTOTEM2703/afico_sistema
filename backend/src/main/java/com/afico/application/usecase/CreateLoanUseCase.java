package com.afico.application.usecase;

import com.afico.application.dto.request.CreateLoanRequest;
import com.afico.application.dto.response.LoanResponse;
import com.afico.application.port.LoanRepositoryPort;
import com.afico.domain.model.AmortizationSchedule;
import com.afico.domain.model.Loan;
import com.afico.domain.service.LoanService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Use Case: Create a new Loan
 * Orchestrates the flow between Controller → Domain → Repository
 *
 * Business Rules Implemented:
 * - RN-01: Sunday exclusion in amortization schedule
 * - RN-02: Traffic light status calculation
 * - RN-03: Loan refinancing support
 * - RF-06: GPS validation for payments
 * - CE-05: Optimistic locking
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CreateLoanUseCase {

    private final LoanService loanService;
    private final LoanRepositoryPort loanRepository;

    /**
     * Create a new loan for a client with complete amortization schedule.
     *
     * Flow:
     * 1. Map CreateLoanRequest → Loan domain entity
     * 2. Validate loan parameters (RN-01, RN-03)
     * 3. Generate amortization schedule (with Sunday exclusion)
     * 4. Save loan + schedule to database
     * 5. Return LoanResponse
     *
     * @param request The create loan request from controller
     * @return LoanResponse with created loan details and schedule
     * @throws IllegalArgumentException if validation fails
     */
    @Transactional
    public LoanResponse createLoan(CreateLoanRequest request) {
        log.info("Creating new loan for client: {}, amount: {}", request.getClientId(), request.getPrincipalAmount());

        // 1. Map DTO to domain entity
        Loan loan = mapRequestToLoan(request);

        // 2. Validate loan parameters
        loanService.validateLoan(loan);

        // 3. Generate amortization schedule (RN-01: Skip Sundays)
        List<AmortizationSchedule> schedule = loanService.generateAmortizationSchedule(loan);
        log.debug("Generated {} installments for loan {}", schedule.size(), loan.getId());

        // 4. Save loan and schedule to database
        Loan savedLoan = loanRepository.save(loan);
        log.info("Loan created successfully with ID: {}", savedLoan.getId());

        // 5. Return response
        return mapLoanToResponse(savedLoan, schedule);
    }

    /**
     * Map CreateLoanRequest DTO to Loan domain entity
     *
     * @param request The request DTO
     * @return The domain Loan entity
     */
    private Loan mapRequestToLoan(CreateLoanRequest request) {
        UUID clientId = UUID.fromString(request.getClientId());
        Loan loan = new Loan(
            clientId,
            request.getPrincipalAmount(),
            request.getInterestRate(),
            request.getFrequency(),
            request.getNumberOfInstallments(),
            request.getStartDate() != null ? request.getStartDate() : LocalDate.now()
        );

        // Additional calculated fields can remain in domain methods (getTotalPayableAmount, etc.)
        loan.setStatus("ACTIVE");
        return loan;
    }

    /**
     * Map Loan domain entity to LoanResponse DTO
     *
     * @param loan The domain loan entity
     * @param schedule The amortization schedule
     * @return The response DTO with schedule
     */
    private LoanResponse mapLoanToResponse(Loan loan, List<AmortizationSchedule> schedule) {
        return LoanResponse.builder()
            .id(loan.getId() != null ? loan.getId().toString() : null)
            .clientId(loan.getClientId() != null ? loan.getClientId().toString() : null)
            .principalAmount(loan.getPrincipalAmount())
            .totalAmount(loan.getTotalPayableAmount())
            .totalInterest(loan.getTotalInterest())
            .interestRate(loan.getInterestRate())
            .frequency(loan.getFrequency())
            .startDate(loan.getStartDate())
            .numberOfInstallments(loan.getNumberOfInstallments())
            .status(loan.getStatus())
            .remainingBalance(loan.getOutstandingBalance())
            .schedule(schedule)
                .createdAt(java.time.LocalDateTime.now())
            .build();
    }
}
