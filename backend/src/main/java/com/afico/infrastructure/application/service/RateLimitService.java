package com.afico.infrastructure.application.service;

import com.afico.domain.model.LoginAttempt;
import com.afico.infrastructure.adapter.out.persistence.repository.LoginAttemptRepository;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * Servicio para Rate Limiting de intentos de login
 * - Bloquea después de X intentos fallidos
 * - Desbloquea automáticamente después de Y minutos
 * - Limpia registros antiguos automáticamente
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class RateLimitService {

    private final LoginAttemptRepository loginAttemptRepository;

    @Value("${app.security.rate-limit.login.max-attempts}")
    private Integer maxLoginAttempts;

    @Value("${app.security.rate-limit.login.lockout-duration-minutes}")
    private Integer lockoutDurationMinutes;

    @Value("${app.security.rate-limit.enabled}")
    private Boolean rateLimitEnabled;

    /**
     * Registra un intento de login fallido
     */
    @Transactional
    public void recordFailedLoginAttempt(String email, HttpServletRequest request) {
        if (!rateLimitEnabled) return;

        String ipAddress = getClientIp(request);
        
        LoginAttempt attempt = loginAttemptRepository
                .findByEmailAndIpAddress(email, ipAddress)
                .orElseGet(() -> {
                    LoginAttempt newAttempt = new LoginAttempt();
                    newAttempt.setEmail(email);
                    newAttempt.setIpAddress(ipAddress);
                    return newAttempt;
                });

        attempt.incrementFailedAttempts();

        // Si alcanzó el máximo de intentos, bloquear
        if (attempt.shouldLock(maxLoginAttempts)) {
            attempt.lock(lockoutDurationMinutes);
            log.warn("Account locked due to too many failed attempts: {} from IP: {}", email, ipAddress);
        }

        loginAttemptRepository.save(attempt);
        
        log.info("Failed login attempt recorded for: {} (attempt {}/{})", 
                 email, attempt.getFailedAttempts(), maxLoginAttempts);
    }

    /**
     * Registra un login exitoso (resetea el contador de intentos)
     */
    @Transactional
    public void recordSuccessfulLogin(String email, HttpServletRequest request) {
        if (!rateLimitEnabled) return;

        String ipAddress = getClientIp(request);
        
        loginAttemptRepository.findByEmailAndIpAddress(email, ipAddress)
                .ifPresent(attempt -> {
                    attempt.unlock();
                    loginAttemptRepository.save(attempt);
                    log.info("Login attempts reset for: {}", email);
                });
    }

    /**
     * Verifica si una cuenta está bloqueada
     */
    public boolean isAccountLocked(String email, HttpServletRequest request) {
        if (!rateLimitEnabled) return false;

        String ipAddress = getClientIp(request);
        
        return loginAttemptRepository.findByEmailAndIpAddress(email, ipAddress)
                .map(LoginAttempt::isCurrentlyLocked)
                .orElse(false);
    }

    /**
     * Obtiene el tiempo restante de bloqueo en minutos
     */
    public long getRemainingLockoutTime(String email, HttpServletRequest request) {
        if (!rateLimitEnabled) return 0;

        String ipAddress = getClientIp(request);
        
        return loginAttemptRepository.findByEmailAndIpAddress(email, ipAddress)
                .filter(LoginAttempt::isCurrentlyLocked)
                .map(attempt -> {
                    LocalDateTime lockedUntil = attempt.getLockedUntil();
                    if (lockedUntil == null) return 0L;
                    
                    long seconds = java.time.Duration.between(LocalDateTime.now(), lockedUntil).getSeconds();
                    return Math.max(0, (seconds / 60) + 1); // Redondea hacia arriba
                })
                .orElse(0L);
    }

    /**
     * Obtiene el número de intentos fallidos restantes
     */
    public int getRemainingAttempts(String email, HttpServletRequest request) {
        if (!rateLimitEnabled) return maxLoginAttempts;

        String ipAddress = getClientIp(request);
        
        return loginAttemptRepository.findByEmailAndIpAddress(email, ipAddress)
                .map(attempt -> Math.max(0, maxLoginAttempts - attempt.getFailedAttempts()))
                .orElse(maxLoginAttempts);
    }

    /**
     * Desbloquea manualmente una cuenta (para admin)
     */
    @Transactional
    public void unlockAccount(String email) {
        loginAttemptRepository.findByEmail(email)
                .ifPresent(attempt -> {
                    attempt.unlock();
                    loginAttemptRepository.save(attempt);
                    log.info("Account manually unlocked: {}", email);
                });
    }

    /**
     * Limpieza automática de intentos antiguos (cada hora)
     */
    @Scheduled(fixedRate = 3600000) // 1 hora
    @Transactional
    public void cleanOldAttempts() {
        if (!rateLimitEnabled) return;

        LocalDateTime threshold = LocalDateTime.now().minusDays(7); // Elimina registros > 7 días
        loginAttemptRepository.deleteOldAttempts(threshold);
        log.info("Cleaned old login attempts (older than 7 days)");
    }

    /**
     * Desbloquea automáticamente cuentas cuyo tiempo expiró (cada 5 minutos)
     */
    @Scheduled(fixedRate = 300000) // 5 minutos
    @Transactional
    public void unlockExpiredAccounts() {
        if (!rateLimitEnabled) return;

        loginAttemptRepository.unlockExpiredAccounts(LocalDateTime.now());
        log.info("Unlocked accounts with expired lockout time");
    }

    /**
     * Extrae la IP del cliente
     */
    private String getClientIp(HttpServletRequest request) {
        String xForwardedFor = request.getHeader("X-Forwarded-For");
        if (xForwardedFor != null && !xForwardedFor.isEmpty()) {
            return xForwardedFor.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
