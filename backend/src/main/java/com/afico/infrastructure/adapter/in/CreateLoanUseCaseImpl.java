package com.afico.infrastructure.adapter.in;

import com.afico.application.port.in.CreateLoanUseCase;
import com.afico.application.port.out.LoadClientPort;
import com.afico.application.port.out.SaveLoanPort;
import com.afico.application.port.out.SaveAmortizationSchedulePort;
import com.afico.domain.model.Loan;
import com.afico.domain.service.LoanService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * CreateLoanUseCaseImpl - Input Port Implementation (Application Service)
 * Hexagonal Architecture: Orchestrates domain and output ports.
 * Implements the CreateLoanUseCase interface.
 *
 * Responsibilities:
 * 1. Validate client existence
 * 2. Map DTO to domain entity
 * 3. Invoke domain business logic
 * 4. Persist data through output ports
 * 5. Return response
 */
@Slf4j
@Service
@Transactional
@RequiredArgsConstructor
public class CreateLoanUseCaseImpl implements CreateLoanUseCase {

    private final SaveLoanPort saveLoanPort;
    private final LoadClientPort loadClientPort;
    private final SaveAmortizationSchedulePort saveAmortizationSchedulePort;
    private final LoanService loanService;

    /**
     * Creates a new loan with complete orchestration of validation, business logic, and persistence.
     *
     * Hexagonal Architecture Flow:
     * Input Port (REST Controller) → Use Case (this method) → Domain Service → Output Ports → Persistence
     *
     * @param clientId The ID of the client requesting the loan
     * @param principalAmount The requested loan amount
     * @param interestRate Annual interest rate (%)
     * @param frequency Payment frequency (DAILY, WEEKLY, MONTHLY)
     * @param numberOfInstallments Number of payment installments
     * @param startDate The loan start date
     * @return The created Loan with generated amortization schedule
     * @throws IllegalArgumentException if client does not exist
     */
    @Override
    public Loan createLoan(Long clientId, BigDecimal principalAmount, BigDecimal interestRate,
                          String frequency, int numberOfInstallments, LocalDate startDate) {

        log.info("Starting loan creation for clientId: {}, amount: {}, frequency: {}, installments: {}",
                clientId, principalAmount, frequency, numberOfInstallments);

        // Step 1: Validate Client
        // Verify that the client exists before proceeding with loan creation
        boolean clientExists = loadClientPort.loadClientById(clientId).isPresent();
        if (!clientExists) {
            log.error("Client not found with ID: {}", clientId);
            throw new IllegalArgumentException("Client with ID " + clientId + " does not exist");
        }

        // Step 2: Map DTO to Entity
        // Create domain model from input parameters
        Loan loan = new Loan(clientId, principalAmount, interestRate, frequency, numberOfInstallments, startDate);
        loan.setStatus("ACTIVE");
        loan.setCreatedDate(LocalDate.now());

        log.debug("Created loan entity for clientId: {}, loanId will be assigned on persistence", clientId);

        // Step 3: Business Logic
        // Generate amortization schedule (RN-01: excludes Sundays for DAILY frequency)
        loanService.generateAmortizationSchedule(loan);
        log.debug("Generated amortization schedule with {} installments", loan.getSchedule().size());

        // Step 4: Persist
        // Save loan entity with cascade to related amortization schedules
        Loan savedLoan = saveLoanPort.saveLoan(loan);
        log.info("Loan persisted successfully with ID: {}", savedLoan.getId());

        // Persist amortization schedule (independent save, supports cascade scenarios)
        if (savedLoan.getSchedule() != null && !savedLoan.getSchedule().isEmpty()) {
            saveAmortizationSchedulePort.saveSchedules(savedLoan.getSchedule());
            log.debug("Amortization schedule persisted with {} entries", savedLoan.getSchedule().size());
        }

        // Step 5: Return
        log.info("Loan creation completed successfully for clientId: {}, loanId: {}",
                clientId, savedLoan.getId());

        return savedLoan;
    }
}
