package com.afico.infrastructure.adapter.out.persistence.repository;

import com.afico.domain.model.RefreshToken;
import com.afico.domain.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {

    /**
     * Busca un refresh token por su valor
     */
    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = "user") // se usa fuera de la transacción
    Optional<RefreshToken> findByToken(String token);

    /**
     * Busca todos los tokens activos de un usuario
     */
    @Query("SELECT rt FROM RefreshToken rt WHERE rt.user = :user AND rt.revoked = false AND rt.expiresAt > :now")
    List<RefreshToken> findActiveTokensByUser(@Param("user") User user, @Param("now") LocalDateTime now);

    /**
     * Busca todos los tokens de un usuario (activos e inactivos)
     */
    List<RefreshToken> findByUser(User user);

    /**
     * Revoca todos los tokens de un usuario
     */
    @Modifying
    @Query("UPDATE RefreshToken rt SET rt.revoked = true WHERE rt.user = :user")
    void revokeAllUserTokens(@Param("user") User user);

    /**
     * Elimina tokens expirados (para limpieza periódica)
     */
    @Modifying
    @Query("DELETE FROM RefreshToken rt WHERE rt.expiresAt < :now OR rt.revoked = true")
    void deleteExpiredAndRevokedTokens(@Param("now") LocalDateTime now);

    /**
     * Cuenta tokens activos de un usuario
     */
    @Query("SELECT COUNT(rt) FROM RefreshToken rt WHERE rt.user = :user AND rt.revoked = false AND rt.expiresAt > :now")
    long countActiveTokensByUser(@Param("user") User user, @Param("now") LocalDateTime now);

    /**
     * Busca tokens por IP (para detección de actividad sospechosa)
     */
    @Query("SELECT rt FROM RefreshToken rt WHERE rt.ipAddress = :ipAddress AND rt.revoked = false AND rt.expiresAt > :now")
    List<RefreshToken> findActiveTokensByIpAddress(@Param("ipAddress") String ipAddress, @Param("now") LocalDateTime now);
}
