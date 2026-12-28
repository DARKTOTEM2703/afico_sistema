package com.afico.infrastructure.adapters.out.persistence.repository;

import com.afico.infrastructure.adapters.out.persistence.entity.Payment;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface PaymentRepository extends JpaRepository<Payment, Long> {

    Optional<Payment> findByAppTransactionId(UUID appTransactionId);

    @EntityGraph(attributePaths = {"client", "loan", "collector"})
    List<Payment> findByLoanIdOrderByPaymentDateDesc(Long loanId);

    @EntityGraph(attributePaths = {"client", "loan", "collector"})
    List<Payment> findByClientIdOrderByPaymentDateDesc(Long clientId);

    // LEFT JOIN en el cobrador: los pagos de la pasarela no tienen y también deben aparecer
    @Query("SELECT p FROM Payment p JOIN FETCH p.client JOIN FETCH p.loan LEFT JOIN FETCH p.collector " +
           "WHERE p.paymentDate >= :from AND p.paymentDate < :to ORDER BY p.paymentDate DESC")
    List<Payment> searchByDateRange(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to, Pageable pageable);

    @Query("SELECT p FROM Payment p JOIN FETCH p.client JOIN FETCH p.loan LEFT JOIN FETCH p.collector " +
           "WHERE p.paymentDate >= :from AND p.paymentDate < :to AND p.status = :status ORDER BY p.paymentDate DESC")
    List<Payment> searchByDateRangeAndStatus(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to,
                                             @Param("status") String status, Pageable pageable);

    @EntityGraph(attributePaths = {"client", "loan", "collector"})
    @Query("SELECT p FROM Payment p WHERE p.collector.id = :collectorId " +
           "AND p.paymentDate >= :from AND p.paymentDate < :to ORDER BY p.paymentDate DESC")
    List<Payment> findByCollectorBetween(@Param("collectorId") UUID collectorId,
                                         @Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    @Query("SELECT COUNT(p) AS count, COALESCE(SUM(p.amount), 0) AS total FROM Payment p " +
           "WHERE p.status = 'COMPLETED' AND p.paymentDate >= :from AND p.paymentDate < :to")
    CollectionTotals collectedBetween(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    @Query("SELECT CAST(p.paymentDate AS LocalDate) AS day, SUM(p.amount) AS total FROM Payment p " +
           "WHERE p.status = 'COMPLETED' AND p.paymentDate >= :from AND p.paymentDate < :to " +
           "GROUP BY CAST(p.paymentDate AS LocalDate) ORDER BY CAST(p.paymentDate AS LocalDate)")
    List<DailyCollection> dailyCollection(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    @Query("SELECT p.loan.id AS loanId, MAX(p.paymentDate) AS paidAt FROM Payment p " +
           "WHERE p.status = 'COMPLETED' AND p.loan.id IN :loanIds GROUP BY p.loan.id")
    List<LastPayment> lastPayments(@Param("loanIds") Collection<Long> loanIds);

    /** Siguiente número de la secuencia usada para generar el código legible. */
    @Query(value = "select nextval('payment_code_seq')", nativeQuery = true)
    long nextPaymentNumber();

    interface CollectionTotals {
        long getCount();
        BigDecimal getTotal();
    }

    interface LastPayment {
        Long getLoanId();
        LocalDateTime getPaidAt();
    }

    interface DailyCollection {
        LocalDate getDay();
        BigDecimal getTotal();
    }
}
