package com.afico.infrastructure.adapter.out.persistence.repository;

import com.afico.infrastructure.adapter.out.persistence.entity.ClientJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface ClientJpaRepository extends JpaRepository<ClientJpaEntity, Long> {

    Optional<ClientJpaEntity> findByMagicLinkToken(UUID token);

    Optional<ClientJpaEntity> findByPhone(String phone);
}
