package com.afico.application.port.out;

import com.afico.domain.model.LoanAdjustment;

import java.util.List;
import java.util.Optional;

public interface AdjustmentPort {

    /** Inserta si no tiene id; si lo tiene, avanza su estado. */
    LoanAdjustment save(LoanAdjustment adjustment);

    Optional<LoanAdjustment> findById(Long id);

    List<LoanAdjustment> findByLoanId(Long loanId);
}
