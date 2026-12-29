package com.afico.infrastructure.adapter.out.persistence.repository;

import com.afico.infrastructure.adapter.out.persistence.entity.IdempotentPayment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;

@Repository
public interface IdempotentPaymentRepository extends JpaRepository<IdempotentPayment, Long> {

    Optional<IdempotentPayment> findByIdempotencyKey(String idempotencyKey);

    /** @return 1 si la clave quedó reservada, 0 si ya existía */
    @Modifying
    @Query(value = """
            INSERT INTO idempotent_payments (idempotency_key, loan_id, amount, status, created_at, updated_at)
            VALUES (:key, :loanId, :amount, 'PENDING', :now, :now)
            ON CONFLICT (idempotency_key) DO NOTHING
            """, nativeQuery = true)
    int insertIfAbsent(@Param("key") String key, @Param("loanId") Long loanId,
                       @Param("amount") BigDecimal amount, @Param("now") LocalDateTime now);

    /** Retoma una reserva que quedó sin resultado. Solo una solicitud puede lograrlo. */
    @Modifying(clearAutomatically = true)
    @Query("UPDATE IdempotentPayment p SET p.updatedAt = :now WHERE p.idempotencyKey = :key " +
           "AND p.status = 'PENDING' AND p.mercadoPagoPaymentId IS NULL AND p.updatedAt < :staleBefore")
    int takeOver(@Param("key") String key, @Param("now") LocalDateTime now,
                 @Param("staleBefore") LocalDateTime staleBefore);
}
