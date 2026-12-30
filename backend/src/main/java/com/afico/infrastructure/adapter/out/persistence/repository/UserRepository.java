package com.afico.infrastructure.adapter.out.persistence.repository;

import com.afico.domain.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UserRepository extends JpaRepository<User, UUID> {

    Optional<User> findByEmail(String email);

    Optional<User> findByMagicLinkToken(String magicLinkToken);

    boolean existsByEmail(String email);

    /** @return 1 si esta llamada gastó el enlace; 0 si ya estaba usado o reemplazado */
    @Modifying
    @Query("UPDATE User u SET u.magicLinkToken = null, u.magicLinkExpiresAt = null WHERE u.magicLinkToken = :hash")
    int consumeMagicLink(@Param("hash") String hash);

    @Query("SELECT u FROM User u WHERE u.role = 'COBRADOR' AND u.status = 'ACTIVE' ORDER BY u.fullName")
    List<User> findActiveCollectors();

    @Query("SELECT COUNT(u) FROM User u WHERE u.role = :role AND u.status = 'ACTIVE'")
    long countActiveUsersByRole(User.UserRole role);
}
