package com.afico.application.port.out;

import com.afico.infrastructure.adapter.out.persistence.LoanApplicationEntity;

public interface SaveLoanApplicationPort {
    LoanApplicationEntity save(LoanApplicationEntity entity);
}
