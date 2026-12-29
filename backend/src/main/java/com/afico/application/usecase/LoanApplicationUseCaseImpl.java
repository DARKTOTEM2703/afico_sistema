package com.afico.application.usecase;

import com.afico.application.dto.request.LoanApplicationRequest;
import com.afico.application.port.in.LoanApplicationUseCase;
import com.afico.application.port.out.SaveLoanApplicationPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class LoanApplicationUseCaseImpl implements LoanApplicationUseCase {

    private final SaveLoanApplicationPort applications;

    @Override
    public void submit(LoanApplicationRequest request) {
        applications.save(request);
    }
}
