package com.afico.infrastructure.persistence.repository;

import com.afico.infrastructure.persistence.entity.IdempotentPayment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * Repositorio JPA para IdempotentPayment
 * 
 * Permite verificar si un pago ya fue procesado y reutilizar su respuesta
 */
@Repository
public interface IdempotentPaymentRepository extends JpaRepository<IdempotentPayment, Long> {

    /**
     * Busca un pago por idempotency key
     * 
     * @param idempotencyKey UUID proporcionado por el cliente
     * @return Optional con el pago si existe
     */
    Optional<IdempotentPayment> findByIdempotencyKey(String idempotencyKey);

    /**
     * Verifica si una clave de idempotencia ya existe
     * 
     * @param idempotencyKey UUID proporcionado por el cliente
     * @return true si ya fue procesada, false si es nueva
     */
    boolean existsByIdempotencyKey(String idempotencyKey);
}
