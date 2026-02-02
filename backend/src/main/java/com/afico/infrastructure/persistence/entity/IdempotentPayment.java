package com.afico.infrastructure.persistence.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Entidad para rastrear pagos por idempotency key
 * 
 * Previene procesamiento duplicado de pagos si:
 * - El cliente reintenta por timeout de red
 * - El usuario hace click 2 veces rápido
 * 
 * Una vez procesado un pago con cierta clave, devolvemos el mismo resultado
 */
@Entity
@Table(name = "idempotent_payments", uniqueConstraints = {
    @UniqueConstraint(columnNames = "idempotency_key", name = "uk_idempotency_key")
})
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class IdempotentPayment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * Clave única proporcionada por el cliente
     * UUID que identifica de forma única un intento de pago
     */
    @Column(nullable = false, unique = true, length = 36)
    private String idempotencyKey;

    /**
     * ID del préstamo siendo pagado
     */
    @Column(nullable = false)
    private Long loanId;

    /**
     * Monto pagado
     */
    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    /**
     * ID de pago generado por Mercado Pago
     * Null si falla el procesamiento
     */
    @Column
    private String mercadoPagoPaymentId;

    /**
     * Estado del pago
     * - PENDING: Procesándose
     * - APPROVED: Pago aprobado
     * - REJECTED: Pago rechazado
     * - FAILED: Error en procesamiento
     */
    @Column(nullable = false)
    @Enumerated(EnumType.STRING)
    private PaymentStatus status;

    /**
     * Mensaje de respuesta o error
     */
    @Column(columnDefinition = "TEXT")
    private String responseMessage;

    /**
     * Token de la tarjeta (almacenado encriptado)
     */
    @Column
    private String cardTokenEncrypted;

    /**
     * Timestamp de creación
     */
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    /**
     * Timestamp de última actualización
     */
    @Column(nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
        if (this.status == null) {
            this.status = PaymentStatus.PENDING;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }

    public enum PaymentStatus {
        PENDING,
        APPROVED,
        REJECTED,
        FAILED
    }
}
