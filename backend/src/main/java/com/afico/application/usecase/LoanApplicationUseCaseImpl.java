package com.afico.application.usecase;

import com.afico.application.dto.request.LoanApplicationRequest;
import com.afico.application.port.in.LoanApplicationUseCase;
import com.afico.application.port.out.SaveLoanApplicationPort;
import com.afico.infrastructure.adapter.out.persistence.LoanApplicationEntity;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
@Slf4j
public class LoanApplicationUseCaseImpl implements LoanApplicationUseCase {

    private final SaveLoanApplicationPort saveLoanApplicationPort;

    @Override
    public void submit(LoanApplicationRequest request) {
        log.info("Processing loan application for: {}", request.getFullName());

        LoanApplicationEntity entity = new LoanApplicationEntity();
        entity.setFullName(request.getFullName());
        entity.setFirstName(request.getFirstName());
        entity.setLastName(request.getLastName());
        entity.setPhone(request.getPhone());
        entity.setRfc(request.getRfc());

        entity.setAddress(request.getAddress());
        if (request.getGeoLat() != null) {
            entity.setGeoLat(java.math.BigDecimal.valueOf(request.getGeoLat()));
        }
        if (request.getGeoLng() != null) {
            entity.setGeoLng(java.math.BigDecimal.valueOf(request.getGeoLng()));
        }

        entity.setIneFrontUrl(request.getIneFrontUrl());
        entity.setIneBackUrl(request.getIneBackUrl());
        entity.setShopPhotoUrl(request.getShopPhotoUrl());
        entity.setProofOfAddressUrl(request.getProofOfAddressUrl());

        entity.setRequestedAmount(request.getRequestedAmount());
        entity.setPaymentPlan(request.getPaymentPlan());
        entity.setCustomPlanDescription(request.getCustomPlanDescription());

        entity.setStatus("PENDING_REVIEW");
        entity.setCreatedAt(LocalDateTime.now());

        saveLoanApplicationPort.save(entity);

        log.info("Loan application persisted (status=PENDING_REVIEW) for: {}", request.getFullName());
    }
}
