package com.afico.application.port.in;

import com.afico.application.dto.request.LoanApplicationRequest;

public interface LoanApplicationUseCase {
    void submit(LoanApplicationRequest request);
}
