package com.afico.domain.model;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

import java.time.LocalDateTime;

/**
 * Login Attempt Tracking para Rate Limiting
 * - Registra intentos de login fallidos
 * - Bloquea usuario después de X intentos
 * - Se resetea automáticamente después del tiempo de bloqueo
 */
@Entity
@Table(name = "login_attempts", indexes = {
    @Index(name = "idx_email", columnList = "email"),
    @Index(name = "idx_ip_address", columnList = "ip_address"),
    @Index(name = "idx_locked_until", columnList = "locked_until")
})
@Data
@NoArgsConstructor
@AllArgsConstructor
public class LoginAttempt {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 255)
    private String email;

    @Column(name = "ip_address", length = 45)
    private String ipAddress;

    @Column(name = "failed_attempts", nullable = false)
    private Integer failedAttempts = 0;

    @Column(name = "last_failed_at")
    private LocalDateTime lastFailedAt;

    @Column(name = "locked_until")
    private LocalDateTime lockedUntil;

    @Column(name = "is_locked", nullable = false)
    private Boolean isLocked = false;

    @PrePersist
    protected void onCreate() {
        if (failedAttempts == null) {
            failedAttempts = 0;
        }
        if (isLocked == null) {
            isLocked = false;
        }
    }

    /**
     * Incrementa el contador de intentos fallidos
     */
    public void incrementFailedAttempts() {
        this.failedAttempts++;
        this.lastFailedAt = LocalDateTime.now();
    }

    /**
     * Bloquea la cuenta hasta una fecha específica
     */
    public void lock(int minutes) {
        this.isLocked = true;
        this.lockedUntil = LocalDateTime.now().plusMinutes(minutes);
    }

    /**
     * Desbloquea la cuenta y resetea intentos
     */
    public void unlock() {
        this.isLocked = false;
        this.failedAttempts = 0;
        this.lockedUntil = null;
        this.lastFailedAt = null;
    }

    /**
     * Verifica si la cuenta está bloqueada
     */
    public boolean isCurrentlyLocked() {
        if (!isLocked) return false;
        if (lockedUntil == null) return false;
        
        // Si el tiempo de bloqueo ya pasó, desbloquear automáticamente
        if (LocalDateTime.now().isAfter(lockedUntil)) {
            unlock();
            return false;
        }
        
        return true;
    }

    /**
     * Verifica si se debe bloquear basado en el número de intentos
     */
    public boolean shouldLock(int maxAttempts) {
        return failedAttempts >= maxAttempts;
    }
}
