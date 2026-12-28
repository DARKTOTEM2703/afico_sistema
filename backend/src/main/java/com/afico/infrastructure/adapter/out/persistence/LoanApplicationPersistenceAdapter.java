package com.afico.infrastructure.adapter.out.persistence;

import com.afico.application.port.out.SaveLoanApplicationPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class LoanApplicationPersistenceAdapter implements SaveLoanApplicationPort {

    private final LoanApplicationJpaRepository repository;

    @Override
    public LoanApplicationEntity save(LoanApplicationEntity entity) {
        if (entity.getId() == null) {
            entity.setId(java.util.UUID.randomUUID());
        }
        if (entity.getCreatedAt() == null) {
            entity.setCreatedAt(java.time.LocalDateTime.now());
        }
        entity.setUpdatedAt(java.time.LocalDateTime.now());
        return repository.save(entity);
    }
}
