package com.afico.infrastructure.adapter.out.persistence.repository;

import com.afico.infrastructure.adapter.out.persistence.entity.LoanJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface LoanJpaRepository extends JpaRepository<LoanJpaEntity, Long> {

    List<LoanJpaEntity> findByClientId(Long clientId);

    List<LoanJpaEntity> findByStatus(String status);
}
