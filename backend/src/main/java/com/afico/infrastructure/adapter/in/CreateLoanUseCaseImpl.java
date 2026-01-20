package com.afico.infrastructure.adapter.in;

import com.afico.application.port.in.CreateLoanUseCase;
import com.afico.application.port.out.LoadClientPort;
import com.afico.application.port.out.SaveLoanPort;
import com.afico.application.port.out.SaveAmortizationSchedulePort;
import com.afico.domain.model.Loan;
import com.afico.domain.service.LoanService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * CreateLoanUseCaseImpl - Input Port Implementation (Application Service)
 * Hexagonal Architecture: Orchestrates domain and output ports.
 * Implements the CreateLoanUseCase interface.
 */
@Service
@Transactional
public class CreateLoanUseCaseImpl implements CreateLoanUseCase {

    @Autowired
    private SaveLoanPort saveLoanPort;

    @Autowired
    private LoadClientPort loadClientPort;

    @Autowired
    private SaveAmortizationSchedulePort saveAmortizationSchedulePort;

    @Autowired
    private LoanService loanService;

    @Override
    public Loan createLoan(Long clientId, BigDecimal principalAmount, BigDecimal interestRate,
                          String frequency, int numberOfInstallments, LocalDate startDate) {
        // TODO: Validate client exists
        // TODO: Validate loan parameters (amounts, rates, dates)
        // TODO: Run eligibility check

        // Create domain model
        Loan loan = new Loan(clientId, principalAmount, interestRate, frequency, numberOfInstallments, startDate);

        // Generate amortization schedule using domain service
        // RN-01: Schedule generation will skip Sundays for DAILY frequency
        loanService.generateAmortizationSchedule(loan);

        // TODO: Apply any approval rules or fees

        // Persist loan
        Loan savedLoan = saveLoanPort.saveLoan(loan);

        // Persist amortization schedule
        saveAmortizationSchedulePort.saveSchedules(loan.getSchedule());

        return savedLoan;
    }
}
