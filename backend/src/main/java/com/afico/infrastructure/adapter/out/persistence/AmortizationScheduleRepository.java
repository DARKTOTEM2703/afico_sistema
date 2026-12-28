package com.afico.infrastructure.adapter.out.persistence;

import com.afico.infrastructure.adapter.out.persistence.entity.AmortizationScheduleJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.UUID;

/**
 * AmortizationScheduleRepository - Spring Data JPA Repository
 * Hexagonal Architecture: Infrastructure adapter for amortization schedule persistence.
 */
@Repository
public interface AmortizationScheduleRepository extends JpaRepository<AmortizationScheduleJpaEntity, Long> {

    /**
     * Finds all schedule items for a specific loan
     *
     * @param loanId The loan ID
     * @return List of schedule items for the loan
     */
    List<AmortizationScheduleJpaEntity> findByLoanId(Long loanId);

    /**
     * Finds pending schedule items for a loan
     *
     * @param loanId The loan ID
     * @param status The status (typically "PENDING" or "OVERDUE")
     * @return List of pending schedule items
     */
    List<AmortizationScheduleJpaEntity> findByLoanIdAndStatus(Long loanId, String status);

    /**
     * Finds schedule items by installment number
     *
     * @param loanId The loan ID
     * @param installmentNumber The installment number
     * @return The specific schedule item
     */
    AmortizationScheduleJpaEntity findByLoanIdAndInstallmentNumber(Long loanId, Integer installmentNumber);
}
