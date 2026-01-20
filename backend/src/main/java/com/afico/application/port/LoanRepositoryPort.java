package com.afico.application.port;

import com.afico.domain.model.Loan;

import java.util.Optional;
import java.util.List;
import java.util.UUID;

/**
 * Output Port: Loan Repository
 * Defines the contract for persisting loans.
 * Implementation in infrastructure layer (JPA Adapter)
 */
public interface LoanRepositoryPort {

    /**
     * Save or update a loan
     * @param loan The loan to persist
     * @return The saved loan with ID
     */
    Loan save(Loan loan);

    /**
     * Find a loan by ID
     * @param id The loan ID
     * @return Optional containing the loan if found
     */
    Optional<Loan> findById(UUID id);

    /**
     * Find all loans for a client
     * @param clientId The client ID
     * @return List of loans for that client
     */
    List<Loan> findByClientId(UUID clientId);

    /**
     * Find all active loans
     * @return List of active loans
     */
    List<Loan> findAllActive();

    /**
     * Delete a loan
     * @param id The loan ID to delete
     */
    void deleteById(UUID id);
}
