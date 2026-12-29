package com.afico.infrastructure.adapter.out.persistence;

import com.afico.application.dto.request.LoanApplicationRequest;
import com.afico.application.port.out.SaveLoanApplicationPort;
import com.afico.infrastructure.adapter.out.persistence.entity.LoanApplicationEntity;
import com.afico.infrastructure.adapter.out.persistence.repository.LoanApplicationJpaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Repository
@RequiredArgsConstructor
public class LoanApplicationPersistenceAdapter implements SaveLoanApplicationPort {

    private static final String PENDING_REVIEW = "PENDING_REVIEW";

    private final LoanApplicationJpaRepository repository;

    @Override
    public void save(LoanApplicationRequest request) {
        LocalDateTime now = LocalDateTime.now();
        repository.save(LoanApplicationEntity.builder()
                .id(UUID.randomUUID())
                .fullName(request.getFullName())
                .firstName(request.getFirstName())
                .lastName(request.getLastName())
                .phone(request.getPhone())
                .rfc(request.getRfc())
                .address(request.getAddress())
                .geoLat(BigDecimal.valueOf(request.getGeoLat()))
                .geoLng(BigDecimal.valueOf(request.getGeoLng()))
                .ineFrontUrl(request.getIneFrontUrl())
                .ineBackUrl(request.getIneBackUrl())
                .shopPhotoUrl(request.getShopPhotoUrl())
                .proofOfAddressUrl(request.getProofOfAddressUrl())
                .requestedAmount(request.getRequestedAmount())
                .paymentPlan(request.getPaymentPlan())
                .customPlanDescription(request.getCustomPlanDescription())
                .status(PENDING_REVIEW)
                .createdAt(now)
                .updatedAt(now)
                .build());
    }
}
