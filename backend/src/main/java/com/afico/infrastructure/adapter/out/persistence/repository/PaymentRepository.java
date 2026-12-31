package com.afico.infrastructure.adapter.out.persistence.repository;

import com.afico.infrastructure.adapter.out.persistence.entity.Payment;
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

    // Cobrado = lo recibido menos lo ya devuelto de ese mismo pago (un reembolso total deja el pago en REFUNDED)
    @Query(value = "SELECT COUNT(*) AS count, COALESCE(SUM(p.amount - COALESCE((SELECT -SUM(m.amount) FROM loan_movements m " +
           "WHERE m.payment_id = p.id AND m.kind = 'REFUND'), 0)), 0) AS total FROM payments p " +
           "WHERE p.status = 'COMPLETED' AND p.payment_date >= :from AND p.payment_date < :to", nativeQuery = true)
    CollectionTotals collectedBetween(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    @Query(value = "SELECT CAST(p.payment_date AS date) AS day, SUM(p.amount - COALESCE((SELECT -SUM(m.amount) FROM loan_movements m " +
           "WHERE m.payment_id = p.id AND m.kind = 'REFUND'), 0)) AS total FROM payments p " +
           "WHERE p.status = 'COMPLETED' AND p.payment_date >= :from AND p.payment_date < :to " +
           "GROUP BY CAST(p.payment_date AS date) ORDER BY 1", nativeQuery = true)
    List<DailyCollection> dailyCollection(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    @Query("SELECT p.loan.id AS loanId, MAX(p.paymentDate) AS paidAt FROM Payment p " +
           "WHERE p.status = 'COMPLETED' AND p.loan.id IN :loanIds GROUP BY p.loan.id")
    List<LastPayment> lastPayments(@Param("loanIds") Collection<Long> loanIds);

    @Query(value = "SELECT payment_id AS paymentId, -SUM(amount) AS total FROM loan_movements " +
           "WHERE kind = 'REFUND' AND payment_id IN (:ids) GROUP BY payment_id", nativeQuery = true)
    List<Refunded> refunds(@Param("ids") Collection<Long> ids);

    /** Devoluciones registradas que el cobrador ya no debe entregar: las pagó él o el cobro fue un error. */
    @Query(value = "SELECT payment_id AS paymentId, SUM(amount) AS total FROM loan_adjustments "
            + "WHERE status = 'EXECUTED' AND cash_delivered_by IN ('COLLECTOR', 'CAPTURE_ERROR') "
            + "AND payment_id IN (:ids) GROUP BY payment_id", nativeQuery = true)
    List<Refunded> cashDeductions(@Param("ids") Collection<Long> ids);

    interface Refunded {
        Long getPaymentId();
        BigDecimal getTotal();
    }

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
