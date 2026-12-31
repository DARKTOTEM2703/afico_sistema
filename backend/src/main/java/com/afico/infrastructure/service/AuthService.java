package com.afico.infrastructure.service;

import com.afico.domain.exception.BusinessRuleException;
import com.afico.domain.exception.ForbiddenOperationException;
import com.afico.domain.exception.InvalidTokenException;
import com.afico.domain.exception.TooManyRequestsException;
import com.afico.domain.model.RefreshToken;
import com.afico.domain.model.User;
import com.afico.infrastructure.adapter.in.web.dto.response.AuthResponse;
import com.afico.infrastructure.adapter.out.persistence.repository.UserRepository;
import com.afico.infrastructure.security.JwtTokenProvider;
import com.afico.infrastructure.security.RateLimitService;
import com.afico.infrastructure.security.RefreshTokenService;
import com.afico.infrastructure.security.TokenHash;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Locale;
import java.util.UUID;

/** Inicio, renovación y cierre de sesión, y cambio de contraseña. */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider tokens;
    private final RefreshTokenService refreshTokens;
    private final RateLimitService attempts;

    private static final String SAME_PASSWORD = "La nueva contraseña debe ser distinta de la actual";

    /** Hash de una contraseña que nadie conoce, para las cuentas que no existen. */
    private volatile String decoyHash;

    public AuthResponse login(String email, String password, HttpServletRequest request) {
        String key = attemptKey(email); // cambiar mayúsculas no da más intentos
        if (attempts.isAccountLocked(key, request)) {
            throw new TooManyRequestsException("Cuenta bloqueada por múltiples intentos fallidos. Intente nuevamente en "
                    + attempts.getRemainingLockoutTime(key, request) + " minutos.");
        }
        // Mismo resultado si la cuenta no existe o la clave es errónea: no se revela qué correos están registrados
        User user = users.findByLogin(email.trim()).orElse(null);
        // Se compara siempre, exista o no la cuenta, para que el tiempo de respuesta tampoco la delate
        boolean matches = passwordEncoder.matches(password, user == null ? decoyHash() : user.getPassword());
        if (user == null || !matches) {
            attempts.recordFailedLoginAttempt(key, request);
            throw new InvalidTokenException("Credenciales inválidas. Intentos restantes: "
                    + attempts.getRemainingAttempts(key, request));
        }
        requireActive(user);
        attempts.recordSuccessfulLogin(key, request);
        return openSession(user, refreshTokens.createRefreshToken(user, request), "Login exitoso");
    }

    private static String attemptKey(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private String decoyHash() {
        if (decoyHash == null) {
            decoyHash = passwordEncoder.encode(UUID.randomUUID().toString());
        }
        return decoyHash;
    }

    /** El token de renovación sirve una sola vez: cada uso entrega otro. */
    public AuthResponse refresh(String value, HttpServletRequest request) {
        RefreshToken current = refreshTokens.findByToken(value)
                .orElseThrow(() -> new InvalidTokenException("Refresh token inválido"));
        requireActive(current.getUser());
        return openSession(current.getUser(), refreshTokens.rotateToken(current, request), "Token renovado exitosamente");
    }

    public AuthResponse.UserData me(String email) {
        return AuthResponse.UserData.of(account(email));
    }

    public void logout(String refreshToken) {
        refreshTokens.revokeToken(refreshToken);
    }

    public void logoutEverywhere(String email) {
        refreshTokens.revokeAllUserTokens(account(email));
    }

    /** Desde el enlace del correo. Quita también el bloqueo por intentos fallidos de quien acaba de demostrar que es suyo. */
    @Transactional
    public void changePasswordWithLink(String token, String newPassword, HttpServletRequest request) {
        String hash = TokenHash.of(token);
        User user = users.findByMagicLinkToken(hash)
                .filter(found -> found.getStatus() == User.UserStatus.ACTIVE)
                .orElseThrow(() -> new InvalidTokenException("El enlace es inválido o ya se usó"));
        if (user.isMagicLinkExpired()) {
            throw new InvalidTokenException("El enlace ya venció");
        }
        // De dos solicitudes simultáneas con el mismo enlace, solo una lo gasta
        if (users.consumeMagicLink(hash) != 1) {
            throw new InvalidTokenException("El enlace es inválido o ya se usó");
        }
        user.setMagicLinkToken(null);
        user.setMagicLinkExpiresAt(null);
        savePassword(user, newPassword);
        attempts.recordSuccessfulLogin(attemptKey(user.getEmail()), request);
    }

    public void changeOwnPassword(String email, String currentPassword, String newPassword) {
        User user = account(email);
        if (!passwordEncoder.matches(currentPassword, user.getPassword())) {
            throw new InvalidTokenException("Contraseña actual incorrecta");
        }
        if (newPassword.equals(currentPassword)) {
            throw new BusinessRuleException(SAME_PASSWORD);
        }
        savePassword(user, newPassword);
    }

    private AuthResponse openSession(User user, RefreshTokenService.Issued refreshToken, String message) {
        user.setLastLogin(LocalDateTime.now());
        users.save(user);
        return new AuthResponse(true, message, tokens.generateToken(user), AuthResponse.UserData.of(user), refreshToken.value());
    }

    /** Cambiar la clave cierra las sesiones abiertas con la anterior. */
    private void savePassword(User user, String newPassword) {
        // Una contraseña temporal la conoce quien la asignó: no puede quedar como definitiva
        if (Boolean.TRUE.equals(user.getRequiresPasswordChange()) && passwordEncoder.matches(newPassword, user.getPassword())) {
            throw new BusinessRuleException(SAME_PASSWORD);
        }
        user.setPassword(passwordEncoder.encode(newPassword));
        user.setRequiresPasswordChange(false);
        users.save(user);
        refreshTokens.revokeAllUserTokens(user);
        log.info("Contraseña cambiada: usuario {}", user.getId());
    }

    private User account(String email) {
        return users.findByEmail(email).orElseThrow(() -> new InvalidTokenException("La sesión ya no es válida"));
    }

    private static void requireActive(User user) {
        if (user.getStatus() != User.UserStatus.ACTIVE) {
            throw new ForbiddenOperationException("Usuario inactivo");
        }
    }
}
