package com.afico.application.port.out;

import com.afico.application.dto.request.LoanApplicationRequest;

public interface SaveLoanApplicationPort {

    /** Guarda la solicitud pendiente de revisión. */
    void save(LoanApplicationRequest request);
}
