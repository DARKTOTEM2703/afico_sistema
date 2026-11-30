package com.afico.infrastructure.application.service;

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
import java.util.List;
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

    @Value("${app.jwt.refresh-expiration}")
    private Long refreshTokenDurationMs;

    /**
     * Crea un nuevo refresh token para el usuario
     */
    @Transactional
    public RefreshToken createRefreshToken(User user, HttpServletRequest request) {
        log.info("Creating refresh token for user: {}", user.getEmail());

        RefreshToken refreshToken = RefreshToken.builder()
                .user(user)
                .token(UUID.randomUUID().toString())
                .expiresAt(LocalDateTime.now().plusSeconds(refreshTokenDurationMs / 1000))
                .createdAt(LocalDateTime.now())
                .revoked(false)
                .ipAddress(getClientIp(request))
                .userAgent(getUserAgent(request))
                .deviceInfo(extractDeviceInfo(request))
                .build();

        return refreshTokenRepository.save(refreshToken);
    }

    /**
     * Busca un token por su valor y verifica si es válido
     */
    public Optional<RefreshToken> findByToken(String token) {
        return refreshTokenRepository.findByToken(token)
                .filter(RefreshToken::isValid);
    }

    /**
     * Verifica si un token es válido (no expirado y no revocado)
     */
    public boolean verifyExpiration(RefreshToken token) {
        if (token.isExpired()) {
            log.warn("Refresh token expired for user: {}", token.getUser().getEmail());
            refreshTokenRepository.delete(token);
            return false;
        }
        return true;
    }

    /**
     * Rota el token: revoca el actual y crea uno nuevo
     * Esta es la mejor práctica de seguridad
     */
    @Transactional
    public RefreshToken rotateToken(RefreshToken oldToken, HttpServletRequest request) {
        log.info("Rotating refresh token for user: {}", oldToken.getUser().getEmail());

        // Revoca el token anterior
        oldToken.revoke();
        refreshTokenRepository.save(oldToken);

        // Crea un nuevo token
        return createRefreshToken(oldToken.getUser(), request);
    }

    /**
     * Revoca un token específico
     */
    @Transactional
    public void revokeToken(String token) {
        refreshTokenRepository.findByToken(token).ifPresent(rt -> {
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
     * Lista todos los tokens activos de un usuario
     */
    public List<RefreshToken> getActiveUserTokens(User user) {
        return refreshTokenRepository.findActiveTokensByUser(user, LocalDateTime.now());
    }

    /**
     * Cuenta cuántos tokens activos tiene un usuario
     */
    public long countActiveUserTokens(User user) {
        return refreshTokenRepository.countActiveTokensByUser(user, LocalDateTime.now());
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
        String xForwardedFor = request.getHeader("X-Forwarded-For");
        if (xForwardedFor != null && !xForwardedFor.isEmpty()) {
            return xForwardedFor.split(",")[0].trim();
        }
        return request.getRemoteAddr();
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
}
