package com.afico.infrastructure.service;

import com.afico.infrastructure.security.TokenHash;
import com.afico.domain.model.User;
import com.afico.infrastructure.adapter.out.email.EmailService;
import com.afico.infrastructure.adapter.out.persistence.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.UUID;

/** Enlaces de un uso para que cada persona cree su contraseña. Enviarlos no cambia la clave ni cierra sesiones. */
@Service
@RequiredArgsConstructor
public class AccessLinkService {

    private static final Duration LIFE = Duration.ofHours(24);

    private final UserRepository users;
    private final EmailService email;

    /** @return false si el correo no salió; en ese caso la cuenta queda como estaba */
    public boolean sendInvitation(User user) {
        return send(user, email::sendWelcomeEmail);
    }

    /** @return false si el correo no salió; en ese caso la cuenta queda como estaba */
    public boolean sendPasswordReset(User user) {
        return send(user, email::sendPasswordResetEmail);
    }

    public boolean wasSentWithin(User user, Duration period) {
        LocalDateTime expiry = user.getMagicLinkExpiresAt();
        return user.getMagicLinkToken() != null && expiry != null
                && expiry.isAfter(LocalDateTime.now().plus(LIFE).minus(period));
    }

    private boolean send(User user, Sender sender) {
        String previousToken = user.getMagicLinkToken();
        LocalDateTime previousExpiry = user.getMagicLinkExpiresAt();
        String token = UUID.randomUUID().toString();
        User saved = store(user, TokenHash.of(token), LocalDateTime.now().plus(LIFE));
        if (sender.send(saved.getEmail(), saved.getFullName(), token)) {
            return true;
        }
        store(saved, previousToken, previousExpiry);
        return false;
    }

    private User store(User user, String token, LocalDateTime expiry) {
        user.setMagicLinkToken(token);
        user.setMagicLinkExpiresAt(expiry);
        return users.save(user);
    }

    @FunctionalInterface
    private interface Sender {
        boolean send(String address, String fullName, String token);
    }
}
