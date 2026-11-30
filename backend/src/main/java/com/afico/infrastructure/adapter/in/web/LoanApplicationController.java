package com.afico.infrastructure.adapter.in.web;

import com.afico.application.dto.request.LoanApplicationRequest;
import com.afico.application.port.in.LoanApplicationUseCase;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.media.Content;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import jakarta.validation.Valid;

/**
 * LoanApplicationController - Loan Onboarding & KYC
 * 
 * Handles client onboarding (Know Your Customer) process including:
 * - Personal information submission
 * - Document uploads (ID, proof of income, etc.)
 * - Initial validation and verification
 * - Application status tracking
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/loans/applications")
@RequiredArgsConstructor
@Tag(name = "Loan Applications", description = "Loan onboarding and KYC (Know Your Customer) process endpoints")
public class LoanApplicationController {

    private final LoanApplicationUseCase loanApplicationUseCase;

    @PostMapping
    @Operation(
        summary = "Submit loan application",
        description = "Submits a new loan application with personal information and documents. Part of the KYC (Know Your Customer) process."
    )
    @ApiResponses(value = {
        @ApiResponse(responseCode = "201", description = "Application submitted successfully. Client will be contacted for verification."),
        @ApiResponse(responseCode = "400", description = "Invalid application data or missing required fields"),
        @ApiResponse(responseCode = "409", description = "Client already has an active application"),
        @ApiResponse(responseCode = "500", description = "Internal server error during application processing")
    })
    public ResponseEntity<Object> submitApplication(@RequestBody @Valid LoanApplicationRequest request) {
        log.info("Nueva solicitud recibida para: {}", request.getFullName());
        // Delegar al use case (persistencia, subida de documentos, validaciones)
        loanApplicationUseCase.submit(request);
        return ResponseEntity.status(HttpStatus.CREATED).body("Solicitud recibida. Nos pondremos en contacto.");
    }

    // Endpoints para secretarias/admin revisen (aprobar/rechazar) se implementarán después
}
