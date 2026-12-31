package com.afico.infrastructure.adapter.out.persistence.repository;

import com.afico.infrastructure.adapter.out.persistence.entity.Loan;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface LoanRepository extends JpaRepository<Loan, Long>, JpaSpecificationExecutor<Loan> {

    /** Bloquea el préstamo: dos cobros simultáneos se aplican uno después del otro. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT l FROM Loan l WHERE l.id = :id")
    Optional<Loan> findByIdForUpdate(@Param("id") Long id);

    @EntityGraph(attributePaths = {"client", "collector"})
    @Override
    Page<Loan> findAll(Specification<Loan> spec, Pageable pageable);

    @EntityGraph(attributePaths = {"client", "collector"})
    @Query("SELECT l FROM Loan l WHERE l.id = :id")
    Optional<Loan> findDetailById(@Param("id") Long id);

    @EntityGraph(attributePaths = {"client", "collector"})
    List<Loan> findByClientIdOrderByCreatedAtDesc(Long clientId);

    boolean existsByClientIdAndCollectorId(Long clientId, UUID collectorId);

    boolean existsByClientIdAndCollectorIdAndStatusIn(Long clientId, UUID collectorId, Collection<String> statuses);

    /**
     * Cartera por cobrar (activa, vencida o en incumplimiento) con cuota vencida o que vence a más tardar en la
     * fecha dada. Los marcados como vencidos entran aunque no tengan fecha.
     */
    @EntityGraph(attributePaths = {"client", "collector"})
    @Query("""
            SELECT l FROM Loan l WHERE l.status IN ('ACTIVE', 'OVERDUE', 'DEFAULTED')
               AND (l.nextPaymentDate <= :until
                    OR (l.nextPaymentDate IS NULL AND l.balance > 0 AND l.dueDate <= :until)
                    OR (l.status <> 'ACTIVE' AND l.balance > 0))
            """)
    List<Loan> findDueUntil(@Param("until") LocalDate until);

    /** Totales de la cartera por cobrar en una sola consulta (no carga préstamos en memoria). */
    @Query("""
            SELECT COUNT(l) AS activeLoans,
                   COALESCE(SUM(l.amount), 0) AS principal,
                   COALESCE(SUM(l.totalAmount), 0) AS totalAmount,
                   COALESCE(SUM(l.paidAmount), 0) AS paidAmount,
                   COALESCE(SUM(l.balance), 0) AS balance,
                   COALESCE(SUM(CASE WHEN COALESCE(l.nextPaymentDate, l.dueDate) < :today OR l.status <> 'ACTIVE'
                       THEN 1 ELSE 0 END), 0) AS overdueLoans,
                   COALESCE(SUM(CASE WHEN COALESCE(l.nextPaymentDate, l.dueDate) < :today OR l.status <> 'ACTIVE'
                       THEN l.balance ELSE 0 END), 0) AS overdueBalance,
                   COALESCE(SUM(CASE WHEN COALESCE(l.nextPaymentDate, l.dueDate) < :veryLateBefore
                       THEN 1 ELSE 0 END), 0) AS veryLateLoans,
                   COALESCE(SUM(CASE WHEN COALESCE(l.nextPaymentDate, l.dueDate) < :veryLateBefore
                       THEN l.balance ELSE 0 END), 0) AS veryLateBalance
            FROM Loan l WHERE l.status IN ('ACTIVE', 'OVERDUE', 'DEFAULTED')
            """)
    PortfolioTotals portfolioTotals(@Param("today") LocalDate today, @Param("veryLateBefore") LocalDate veryLateBefore);

    /** Siguiente número de la secuencia usada para generar el código legible. */
    @Query(value = "select nextval('loan_code_seq')", nativeQuery = true)
    long nextLoanNumber();

    interface PortfolioTotals {
        long getActiveLoans();
        BigDecimal getPrincipal();
        BigDecimal getTotalAmount();
        BigDecimal getPaidAmount();
        BigDecimal getBalance();
        long getOverdueLoans();
        BigDecimal getOverdueBalance();
        long getVeryLateLoans();
        BigDecimal getVeryLateBalance();
    }
}
