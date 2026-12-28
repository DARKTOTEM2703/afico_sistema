package com.afico.infrastructure.adapter.out.persistence.repository;

import com.afico.domain.model.User;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface UserJpaRepository extends JpaRepository<User, UUID> {
    
    /**
     * Buscar usuario por email
     */
    Optional<User> findByEmail(String email);
    
    /**
     * Buscar usuario por magic link token
     */
    Optional<User> findByMagicLinkToken(String magicLinkToken);
    
    /**
     * Verificar si un email existe
     */
    boolean existsByEmail(String email);
    
    /**
     * Buscar cobradores activos
     */
    @Query("SELECT u FROM User u WHERE u.role = 'COBRADOR' AND u.status = 'ACTIVE'")
    List<User> findActiveCollectors();
    
    /**
     * Buscar cobradores por zona
     */
    @Query("SELECT u FROM User u WHERE u.role = 'COBRADOR' AND u.zone = :zone AND u.status = 'ACTIVE'")
    List<User> findCollectorsByZone(@Param("zone") String zone);
    
    /**
     * Buscar usuarios por rol
     */
    List<User> findByRole(User.UserRole role);
}
