package com.afico.infrastructure.adapter.out.persistence.repository;

import com.afico.domain.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UserRepository extends JpaRepository<User, UUID> {

    Optional<User> findByEmail(String email);

    Optional<User> findByMagicLinkToken(String magicLinkToken);

    boolean existsByEmail(String email);

    @Query("SELECT u FROM User u WHERE u.role = 'COBRADOR' AND u.status = 'ACTIVE' ORDER BY u.fullName")
    List<User> findActiveCollectors();

    @Query("SELECT COUNT(u) FROM User u WHERE u.role = :role AND u.status = 'ACTIVE'")
    long countActiveUsersByRole(User.UserRole role);
}
