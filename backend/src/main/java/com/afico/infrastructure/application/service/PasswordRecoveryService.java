package com.afico.infrastructure.application.service;

import com.afico.domain.model.User;
import com.afico.infrastructure.adapter.out.persistence.repository.UserJpaRepository;
import com.afico.infrastructure.security.RequestCounter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * "Olvidé mi contraseña". Quien pregunta nunca sabe si la cuenta existe: ni por la respuesta ni por lo que tarda.
 * Pedir el enlace no cambia la cuenta: la contraseña y las sesiones siguen igual hasta que se usa.
 */
@Slf4j
@Service
public class PasswordRecoveryService {

    private static final int MAX_PER_MINUTE = 5;
    private static final Duration LINK_LIFE = Duration.ofHours(24);
    /** Evita llenar de correos a alguien y que un enlace recién enviado deje de servir. */
    private static final Duration COOLDOWN = Duration.ofMinutes(5);

    private final UserJpaRepository users;
    private final EmailService email;
    private final RequestCounter counter;
    private final long minResponseMs;

    public PasswordRecoveryService(UserJpaRepository users, EmailService email, RequestCounter counter,
                                   @Value("${app.security.password-recovery.min-response-ms:4000}") long minResponseMs) {
        this.users = users;
        this.email = email;
        this.counter = counter;
        this.minResponseMs = minResponseMs;
    }

    /** @return false si esa IP ya hizo demasiadas solicitudes */
    public boolean request(String address, String clientIp) {
        if (counter.increment("recuperar:" + clientIp) > MAX_PER_MINUTE) {
            return false;
        }
        long start = System.nanoTime();
        try {
            users.findByEmail(address.trim()).filter(PasswordRecoveryService::canRecover).ifPresent(this::sendLink);
        } catch (RuntimeException e) {
            log.error("No se pudo procesar la recuperación de contraseña: {}", e.getMessage());
        }
        waitUntil(start);
        return true;
    }

    /** Los clientes entran con su enlace personal, no con contraseña. */
    private static boolean canRecover(User user) {
        LocalDateTime expiry = user.getMagicLinkExpiresAt();
        boolean justSent = user.getMagicLinkToken() != null && expiry != null
                && expiry.isAfter(LocalDateTime.now().plus(LINK_LIFE).minus(COOLDOWN));
        return user.getStatus() == User.UserStatus.ACTIVE && user.getRole() != User.UserRole.CLIENT && !justSent;
    }

    private void sendLink(User user) {
        String previousToken = user.getMagicLinkToken();
        LocalDateTime previousExpiry = user.getMagicLinkExpiresAt();
        String token = UUID.randomUUID().toString();
        user.setMagicLinkToken(token);
        user.setMagicLinkExpiresAt(LocalDateTime.now().plus(LINK_LIFE));
        User saved = users.save(user);
        if (!email.sendPasswordResetEmail(saved.getEmail(), saved.getFullName(), token)) {
            saved.setMagicLinkToken(previousToken); // sin correo no hay espera: puede reintentar enseguida
            saved.setMagicLinkExpiresAt(previousExpiry);
            users.save(saved);
        }
    }

    private void waitUntil(long start) {
        long left = minResponseMs - Duration.ofNanos(System.nanoTime() - start).toMillis();
        if (left <= 0) {
            return;
        }
        try {
            Thread.sleep(left);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
