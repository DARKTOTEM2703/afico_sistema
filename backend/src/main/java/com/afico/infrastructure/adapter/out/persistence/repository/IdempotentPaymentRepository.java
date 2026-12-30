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

    /** Bloquea el préstamo mientras se reserva: dos claves distintas no pueden reservar a la vez. */
    @Query(value = "SELECT id FROM loans WHERE id = :loanId FOR UPDATE", nativeQuery = true)
    Optional<Long> lockLoan(@Param("loanId") Long loanId);

    /**
     * Cobros del préstamo con otra clave que aún pueden cargar la tarjeta o cuyo cargo no se ve en el saldo:
     * en proceso, sin resultado conocido o aprobados sin pago registrado.
     */
    @Query(value = """
            SELECT COUNT(*) FROM idempotent_payments i
             WHERE i.loan_id = :loanId AND i.idempotency_key <> :key
               AND (i.status = 'PENDING' OR (i.status = 'APPROVED' AND i.mercado_pago_payment_id IS NOT NULL))
               AND NOT EXISTS (SELECT 1 FROM payments p
                                WHERE p.loan_id = i.loan_id AND p.external_reference_id = i.mercado_pago_payment_id
                                  AND p.status IN ('COMPLETED', 'CANCELLED', 'REFUNDED'))
            """, nativeQuery = true)
    long countOpenCharges(@Param("loanId") Long loanId, @Param("key") String key);

    /** @return cómo quedó el cargo en los pagos del préstamo, si la pasarela ya lo informó */
    @Query(value = "SELECT status FROM payments WHERE loan_id = :loanId AND external_reference_id = :gatewayId " +
            "AND payment_source = 'AUTOMATIC'", nativeQuery = true)
    Optional<String> recordedStatus(@Param("loanId") Long loanId, @Param("gatewayId") String gatewayId);

    /** Para un cobro cuya respuesta nunca llegó: el aviso de la pasarela trae la clave y dice cuál fue. */
    @Modifying
    @Query("UPDATE IdempotentPayment p SET p.mercadoPagoPaymentId = :gatewayId WHERE p.idempotencyKey = :key " +
           "AND p.loanId = :loanId AND p.status = 'PENDING' AND p.mercadoPagoPaymentId IS NULL")
    void linkGatewayPayment(@Param("key") String key, @Param("loanId") Long loanId,
                            @Param("gatewayId") String gatewayId);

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
