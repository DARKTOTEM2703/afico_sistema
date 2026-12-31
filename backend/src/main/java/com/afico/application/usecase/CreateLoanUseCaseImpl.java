package com.afico.application.usecase;

import com.afico.application.dto.LoanConditions;
import com.afico.application.port.in.CreateLoanUseCase;
import com.afico.application.port.out.BusinessCalendar;
import com.afico.application.port.out.LoadClientPort;
import com.afico.application.port.out.SaveLoanPort;
import com.afico.application.port.out.SaveAmortizationSchedulePort;
import com.afico.domain.exception.BusinessRuleException;
import com.afico.domain.exception.ResourceNotFoundException;
import com.afico.domain.model.Loan;
import com.afico.domain.service.LoanService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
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
    private final BusinessCalendar calendar;
    private final com.afico.application.dto.FirstPaymentLimit firstPaymentLimit;

    @Override
    public Loan createLoan(Long clientId, LoanConditions conditions, LocalDate startDate, java.util.UUID collectorId) {

        log.info("Starting loan creation for clientId: {}, frequency: {}, method: {}, installments: {}",
                clientId, conditions.frequency(), conditions.method(), conditions.installments());

        // Step 1: Validate Client
        var client = loadClientPort.loadClientById(clientId)
                .orElseThrow(() -> new ResourceNotFoundException("Cliente no encontrado"));
        if (!"ACTIVE".equals(client.getStatus())) {
            throw new BusinessRuleException("El cliente no está activo; no puede recibir préstamos");
        }

        // Step 2: Map DTO to Entity
        Loan loan = new Loan(clientId, conditions.principal(), conditions.interestRate(), conditions.frequency(),
                conditions.installments(), conditions.firstPayment(startDate, calendar.today(), firstPaymentLimit.days()),
                conditions.method());
        loan.setTermMonths(conditions.termMonths());
        loan.setGrantedOn(calendar.today());
        loan.setStatus("ACTIVE");
        loan.setCollectorId(collectorId);

        log.debug("Created loan entity for clientId: {}, loanId will be assigned on persistence", clientId);

        // Step 3: Business Logic - generate schedule (loanId may be null for new loans)
        loanService.generateAmortizationSchedule(loan);
        log.debug("Generated amortization schedule with {} installments", loan.getSchedule().size());

        // Step 4: Persist loan first to get ID
        Loan savedLoan = saveLoanPort.saveLoan(loan);
        log.info("Loan persisted successfully with ID: {}", savedLoan.getId());

        // Step 5: Set loanId on schedules (was null during generation) and persist
        if (savedLoan.getSchedule() != null && !savedLoan.getSchedule().isEmpty()) {
            savedLoan.getSchedule().forEach(s -> s.setLoanId(savedLoan.getId()));
            saveAmortizationSchedulePort.saveSchedules(savedLoan.getSchedule());
            log.debug("Amortization schedule persisted with {} entries", savedLoan.getSchedule().size());
        }

        log.info("Loan creation completed successfully for clientId: {}, loanId: {}",
                clientId, savedLoan.getId());

        return savedLoan;
    }
}
