package com.afico.infrastructure.adapter.in;

import com.afico.application.port.in.LoadLoanUseCase;
import com.afico.application.port.out.SaveAmortizationSchedulePort;
import com.afico.application.port.out.SaveLoanPort;
import com.afico.domain.model.Loan;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class LoadLoanUseCaseImpl implements LoadLoanUseCase {

    private final SaveLoanPort saveLoanPort;
    private final SaveAmortizationSchedulePort saveAmortizationSchedulePort;

    @Override
    public Optional<Loan> getLoanById(UUID loanId) {
        return saveLoanPort.findById(loanId).map(loan -> {
            loan.setSchedule(saveAmortizationSchedulePort.findByLoanId(loanId));
            return loan;
        });
    }

    @Override
    public List<Loan> getLoansByClientId(UUID clientId) {
        return saveLoanPort.findByClientId(clientId);
    }

    @Override
    public List<Loan> getAllActiveLoans() {
        return saveLoanPort.findAllActive();
    }
}
