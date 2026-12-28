package com.afico.infrastructure.adapter.out.persistence.repository;

import com.afico.infrastructure.adapter.out.persistence.entity.AmortizationScheduleJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface AmortizationScheduleJpaRepository extends JpaRepository<AmortizationScheduleJpaEntity, Long> {

    List<AmortizationScheduleJpaEntity> findByLoanIdOrderByInstallmentNumber(Long loanId);
}
