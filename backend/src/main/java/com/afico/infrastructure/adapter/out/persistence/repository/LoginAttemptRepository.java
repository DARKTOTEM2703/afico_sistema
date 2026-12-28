package com.afico.infrastructure.adapter.out.persistence.repository;

import com.afico.domain.model.LoginAttempt;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Optional;

@Repository
public interface LoginAttemptRepository extends JpaRepository<LoginAttempt, Long> {

    /**
     * Busca registro de intentos por email
     */
    Optional<LoginAttempt> findByEmail(String email);

    /**
     * Busca registro de intentos por IP
     */
    Optional<LoginAttempt> findByIpAddress(String ipAddress);

    /**
     * Busca registro de intentos por email e IP (combinado)
     */
    Optional<LoginAttempt> findByEmailAndIpAddress(String email, String ipAddress);

    /**
     * Elimina registros de intentos antiguos (limpieza)
     */
    @Modifying
    @Query("DELETE FROM LoginAttempt la WHERE la.lastFailedAt < :threshold AND la.isLocked = false")
    void deleteOldAttempts(@Param("threshold") LocalDateTime threshold);

    /**
     * Desbloquea cuentas cuyo tiempo de bloqueo ya expiró
     */
    @Modifying
    @Query("UPDATE LoginAttempt la SET la.isLocked = false, la.failedAttempts = 0, la.lockedUntil = null WHERE la.lockedUntil < :now AND la.isLocked = true")
    void unlockExpiredAccounts(@Param("now") LocalDateTime now);
}
