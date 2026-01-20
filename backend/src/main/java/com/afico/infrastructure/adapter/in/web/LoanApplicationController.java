package com.afico.infrastructure.adapter.in.web;

import com.afico.application.dto.request.LoanApplicationRequest;
import com.afico.application.port.in.LoanApplicationUseCase;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import jakarta.validation.Valid;

/**
 * Controller para recibir solicitudes de préstamo (onboarding / KYC)
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/loans/applications")
@RequiredArgsConstructor
public class LoanApplicationController {

    private final LoanApplicationUseCase loanApplicationUseCase;

    @PostMapping
    public ResponseEntity<Object> submitApplication(@RequestBody @Valid LoanApplicationRequest request) {
        log.info("Nueva solicitud recibida para: {}", request.getFullName());
        // Delegar al use case (persistencia, subida de documentos, validaciones)
        loanApplicationUseCase.submit(request);
        return ResponseEntity.status(HttpStatus.CREATED).body("Solicitud recibida. Nos pondremos en contacto.");
    }

    // Endpoints para secretarias/admin revisen (aprobar/rechazar) se implementarán después
}
