package com.afico.infrastructure.service;

import com.afico.domain.exception.TooManyRequestsException;
import com.afico.domain.model.User;
import com.afico.infrastructure.adapter.out.persistence.repository.UserRepository;
import com.afico.infrastructure.security.RequestCounter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Duration;

/** "Olvidé mi contraseña". Quien pregunta nunca sabe si la cuenta existe: ni por la respuesta ni por lo que tarda. */
@Slf4j
@Service
public class PasswordRecoveryService {

    private static final int MAX_PER_MINUTE = 5;
    /** Evita llenar de correos a alguien y que un enlace recién enviado deje de servir. */
    private static final Duration COOLDOWN = Duration.ofMinutes(5);

    private final UserRepository users;
    private final AccessLinkService links;
    private final RequestCounter counter;
    private final long minResponseMs;

    public PasswordRecoveryService(UserRepository users, AccessLinkService links, RequestCounter counter,
                                   @Value("${app.security.password-recovery.min-response-ms:4000}") long minResponseMs) {
        this.users = users;
        this.links = links;
        this.counter = counter;
        this.minResponseMs = minResponseMs;
    }

    public void request(String address, String clientIp) {
        if (counter.increment("recuperar:" + clientIp) > MAX_PER_MINUTE) {
            throw new TooManyRequestsException("Demasiadas solicitudes. Espera un minuto e inténtalo de nuevo.");
        }
        long start = System.nanoTime();
        try {
            users.findByEmail(address.trim()).filter(this::canRecover).ifPresent(links::sendPasswordReset);
        } catch (RuntimeException e) {
            log.error("No se pudo procesar la recuperación de contraseña: {}", e.getMessage());
        }
        waitUntilMinimum(start);
    }

    /** Los clientes entran con su enlace personal, no con contraseña. */
    private boolean canRecover(User user) {
        return user.getStatus() == User.UserStatus.ACTIVE && user.getRole() != User.UserRole.CLIENT
                && !links.wasSentWithin(user, COOLDOWN);
    }

    private void waitUntilMinimum(long start) {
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
