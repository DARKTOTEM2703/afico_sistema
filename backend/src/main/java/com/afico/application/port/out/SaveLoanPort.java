package com.afico.application.port.out;

import com.afico.domain.model.Loan;

import java.util.List;
import java.util.Optional;

/**
 * Output Port: Save Loan
 * Defines the contract for persisting loans.
 */
public interface SaveLoanPort {

    Loan saveLoan(Loan loan);

    Optional<Loan> findById(Long id);

    /** Carga el préstamo bloqueado hasta el fin de la transacción, con su cronograma. */
    Optional<Loan> findByIdForUpdate(Long id);

    List<Loan> findByClientId(Long clientId);
}
