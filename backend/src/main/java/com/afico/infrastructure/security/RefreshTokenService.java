package com.afico.infrastructure.security;

import com.afico.domain.exception.InvalidTokenException;
import com.afico.domain.model.RefreshToken;
import com.afico.domain.model.User;
import com.afico.infrastructure.adapter.out.persistence.repository.RefreshTokenRepository;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

/**
 * Servicio para gestionar Refresh Tokens
 * - Crea tokens con expiración de 7 días
 * - Rota tokens en cada uso (genera nuevo token)
 * - Revoca tokens manualmente
 * - Limpia tokens expirados automáticamente
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class RefreshTokenService {

    private final RefreshTokenRepository refreshTokenRepository;
    private final ClientIpResolver clientIp;

    @Value("${app.jwt.refresh-expiration}")
    private Long refreshTokenDurationMs;

    /**
     * Crea un nuevo refresh token para el usuario
     */
    @Transactional
    public Issued createRefreshToken(User user, HttpServletRequest request) {
        log.info("Creating refresh token for user: {}", user.getEmail());

        String value = UUID.randomUUID().toString();
        RefreshToken refreshToken = RefreshToken.builder()
                .user(user)
                .token(TokenHash.of(value))
                .expiresAt(LocalDateTime.now().plusSeconds(refreshTokenDurationMs / 1000))
                .createdAt(LocalDateTime.now())
                .revoked(false)
                .ipAddress(getClientIp(request))
                .userAgent(getUserAgent(request))
                .deviceInfo(extractDeviceInfo(request))
                .build();

        refreshTokenRepository.save(refreshToken);
        return new Issued(refreshToken, value);
    }

    /**
     * Busca un token por su valor y verifica si es válido
     */
    public Optional<RefreshToken> findByToken(String token) {
        return refreshTokenRepository.findByToken(TokenHash.of(token))
                .filter(RefreshToken::isValid);
    }

    /**
     * Rota el token: revoca el actual y crea uno nuevo. La revocación es atómica: si dos solicitudes
     * presentan el mismo token a la vez, solo una obtiene sesión.
     */
    @Transactional
    public Issued rotateToken(RefreshToken oldToken, HttpServletRequest request) {
        log.info("Rotating refresh token for user: {}", oldToken.getUser().getEmail());

        if (refreshTokenRepository.revokeIfActive(oldToken.getId()) != 1) {
            throw new InvalidTokenException("Refresh token inválido");
        }
        return createRefreshToken(oldToken.getUser(), request);
    }

    /**
     * Revoca un token específico
     */
    @Transactional
    public void revokeToken(String token) {
        refreshTokenRepository.findByToken(TokenHash.of(token)).ifPresent(rt -> {
            rt.revoke();
            refreshTokenRepository.save(rt);
            log.info("Refresh token revoked for user: {}", rt.getUser().getEmail());
        });
    }

    /**
     * Revoca todos los tokens de un usuario (útil para logout global)
     */
    @Transactional
    public void revokeAllUserTokens(User user) {
        refreshTokenRepository.revokeAllUserTokens(user);
        log.info("All refresh tokens revoked for user: {}", user.getEmail());
    }

    /**
     * Limpieza automática de tokens expirados (cada 6 horas)
     */
    @Scheduled(fixedRate = 21600000) // 6 horas
    @Transactional
    public void cleanExpiredTokens() {
        log.info("Running scheduled cleanup of expired refresh tokens");
        refreshTokenRepository.deleteExpiredAndRevokedTokens(LocalDateTime.now());
    }

    /**
     * Extrae la IP del cliente desde el request
     */
    private String getClientIp(HttpServletRequest request) {
        return clientIp.resolve(request);
    }

    /**
     * Obtiene el User-Agent del request
     */
    private String getUserAgent(HttpServletRequest request) {
        return request.getHeader("User-Agent");
    }

    /**
     * Extrae información del dispositivo desde User-Agent
     */
    private String extractDeviceInfo(HttpServletRequest request) {
        String userAgent = getUserAgent(request);
        if (userAgent == null) return "Unknown Device";

        // Detección básica de dispositivo
        if (userAgent.contains("Mobile")) {
            if (userAgent.contains("iPhone")) return "iPhone";
            if (userAgent.contains("Android")) return "Android Mobile";
            return "Mobile Device";
        } else if (userAgent.contains("Tablet") || userAgent.contains("iPad")) {
            return "Tablet";
        } else {
            if (userAgent.contains("Windows")) return "Windows PC";
            if (userAgent.contains("Mac")) return "Mac";
            if (userAgent.contains("Linux")) return "Linux PC";
            return "Desktop";
        }
    }
    /** El token recién creado: {@code value} es lo único que se entrega y no queda guardado. */
    public record Issued(RefreshToken stored, String value) {
    }
}
