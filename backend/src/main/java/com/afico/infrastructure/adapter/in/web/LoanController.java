package com.afico.infrastructure.adapter.in.web;

import com.afico.application.dto.request.CreateLoanRequest;
import com.afico.application.dto.response.LoanResponse;
import com.afico.application.port.in.CreateLoanUseCase;
import com.afico.application.port.in.ProcessPaymentUseCase;
import com.afico.application.port.in.RefinanceLoanUseCase;
import com.afico.domain.model.Loan;
import com.afico.domain.model.Payment;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * LoanController - REST Adapter (Input)
 * Hexagonal Architecture: Adapter that exposes loan operations via REST API.
 *
 * Responsibilities:
 * - Receive HTTP requests
 * - Validate input data (@Valid)
 * - Orchestrate use cases
 * - Return HTTP responses with appropriate status codes
 * - Handle CORS and cross-origin requests
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/loans")
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@Tag(name = "Préstamos", description = "Endpoints para creación, recuperación y procesamiento de pagos de préstamos")
public class LoanController {

    private final CreateLoanUseCase createLoanUseCase;
    private final ProcessPaymentUseCase processPaymentUseCase;
    private final RefinanceLoanUseCase refinanceLoanUseCase;

    /**
     * Creates a new loan via REST API
     *
     * Endpoint: POST /api/v1/loans
     * Hexagonal Architecture: REST Adapter → Input Port → Use Case → Domain → Persistence
     *
     * @param request Valid CreateLoanRequest with required fields:
     *                 - clientId (required, positive)
     *                 - principalAmount (required, 100-100000)
     *                 - interestRate (required, 0-100%)
     *                 - frequency (required, DAILY or WEEKLY)
     *                 - numberOfInstallments (required, 1-365)
     *                 - startDate (required, present or future)
     * @return ResponseEntity with status 201 (Created) containing LoanResponse
     * @throws IllegalArgumentException if client does not exist
     * @throws jakarta.validation.ConstraintViolationException if validation fails
     */
    @PostMapping
    @Operation(
        summary = "Crear un nuevo préstamo",
        description = "Crea un nuevo préstamo para un cliente con términos especificados. Genera automáticamente el cronograma de amortización."
    )
    @ApiResponses(value = {
        @ApiResponse(responseCode = "201", description = "Préstamo creado exitosamente",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = LoanResponse.class))),
        @ApiResponse(responseCode = "400", description = "Parámetros de entrada inválidos"),
        @ApiResponse(responseCode = "404", description = "Cliente no encontrado"),
        @ApiResponse(responseCode = "500", description = "Error interno del servidor")
    })
    public ResponseEntity<LoanResponse> createLoan(@RequestBody @Valid CreateLoanRequest request) {
        log.info("Received loan creation request for clientId: {}, amount: {}",
                request.getClientId(), request.getPrincipalAmount());

        try {
            // Step 1: Call use case to create loan
            Loan createdLoan = createLoanUseCase.createLoan(
                    request.getClientId(),
                    request.getPrincipalAmount(),
                    request.getInterestRate(),
                    request.getFrequency(),
                    request.getNumberOfInstallments(),
                    request.getStartDate()
            );

            // Step 2: Map domain model to response DTO
            LoanResponse response = mapLoanToResponse(createdLoan);

            log.info("Loan created successfully with ID: {} for clientId: {}",
                    response.getId(), response.getClientId());

            // Step 3: Return 201 Created with response body
            return ResponseEntity.status(HttpStatus.CREATED).body(response);

        } catch (IllegalArgumentException ex) {
            log.warn("Validation error during loan creation: {}", ex.getMessage());
            throw ex;
        } catch (Exception ex) {
            log.error("Unexpected error during loan creation", ex);
            throw ex;
        }
    }

    /**
     * Retrieves a loan by ID
     *
     * @param loanId The ID of the loan
     * @return ResponseEntity with status 200 (OK) if found, 404 (Not Found) otherwise
     */
    @GetMapping("/{loanId}")
    @Operation(
        summary = "Get loan details",
        description = "Retrieves detailed information for a specific loan"
    )
    @ApiResponses(value = {
        @ApiResponse(responseCode = "200", description = "Loan found",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = LoanResponse.class))),
        @ApiResponse(responseCode = "404", description = "Loan not found"),
        @ApiResponse(responseCode = "500", description = "Internal server error")
    })
    public ResponseEntity<LoanResponse> getLoan(@PathVariable Long loanId) {
        log.info("Fetching loan with ID: {}", loanId);
        // TODO: Implement loan retrieval via LoadLoanPort
        return ResponseEntity.ok(new LoanResponse());
    }

    /**
     * Processes a payment for a loan
     *
     * @param loanId The ID of the loan
     * @param request ProcessPaymentRequest containing payment details
     * @return ResponseEntity with status 201 (Created) containing payment confirmation
     */
    @PostMapping("/{loanId}/payments")
    @Operation(
        summary = "Process a loan payment",
        description = "Records a payment for a loan with optional GPS coordinates for audit trail"
    )
    @ApiResponses(value = {
        @ApiResponse(responseCode = "201", description = "Payment processed successfully"),
        @ApiResponse(responseCode = "400", description = "Invalid payment amount"),
        @ApiResponse(responseCode = "404", description = "Loan not found"),
        @ApiResponse(responseCode = "409", description = "Loan status does not allow payments"),
        @ApiResponse(responseCode = "500", description = "Internal server error")
    })
    public ResponseEntity<Object> processPayment(@PathVariable Long loanId,
                                                 @RequestBody @Valid ProcessPaymentRequest request) {
        log.info("Processing payment for loanId: {}, amount: {}", loanId, request.getAmount());
        // TODO: Implement payment processing
        return ResponseEntity.status(HttpStatus.CREATED).build();
    }

    /**
     * Refinances an existing loan
     *
     * @param loanId The ID of the loan to refinance
     * @return ResponseEntity with status 201 (Created) containing the new loan
     */
    @PostMapping("/{loanId}/refinance")
    @Operation(
        summary = "Refinance a loan",
        description = "Creates a new loan to replace an existing one with adjusted terms"
    )
    @ApiResponses(value = {
        @ApiResponse(responseCode = "201", description = "Loan refinanced successfully"),
        @ApiResponse(responseCode = "404", description = "Loan not found"),
        @ApiResponse(responseCode = "409", description = "Loan cannot be refinanced in current state"),
        @ApiResponse(responseCode = "500", description = "Internal server error")
    })
    public ResponseEntity<LoanResponse> refinanceLoan(@PathVariable Long loanId) {
        log.info("Refinancing loan with ID: {}", loanId);
        // TODO: Implement loan refinancing logic
        return ResponseEntity.status(HttpStatus.CREATED).build();
    }

    // ==================== Helper Methods ====================

    /**
     * Maps a Loan domain model to a LoanResponse DTO
     *
     * @param loan The loan domain entity
     * @return LoanResponse DTO ready for REST response
     */
    private LoanResponse mapLoanToResponse(Loan loan) {
        return LoanResponse.builder()
                .id(loan.getId())
                .clientId(loan.getClientId())
                .principalAmount(loan.getPrincipalAmount())
                .interestRate(loan.getInterestRate())
                .totalAmount(loan.getTotalPayableAmount())
                .totalInterest(loan.getTotalInterest())
                .remainingBalance(loan.getOutstandingBalance())
                .frequency(loan.getFrequency())
                .numberOfInstallments(loan.getNumberOfInstallments())
                .paidInstallments(0)
                .startDate(loan.getStartDate())
                .endDate(loan.getEndDate())
                .status(loan.getStatus())
                .previousLoanId(loan.getPreviousLoanId())
                .rolloverBalance(loan.getRolloverBalance())
                .rolloverDate(loan.getRolloverDate())
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .version(1)
                .build();
    }

    // ==================== DTOs ====================

    /**
     * CreateLoanRequest DTO - Moved to application.dto.request package
     * This is now imported from CreateLoanRequest
     * Kept here for backward compatibility during migration
     */
    public static class ProcessPaymentRequest {
        private BigDecimal amount;
        private String paymentMethod;
        private Double gpsLat;
        private Double gpsLng;

        // Constructors
        public ProcessPaymentRequest() {
        }

        public ProcessPaymentRequest(BigDecimal amount, String paymentMethod, Double gpsLat, Double gpsLng) {
            this.amount = amount;
            this.paymentMethod = paymentMethod;
            this.gpsLat = gpsLat;
            this.gpsLng = gpsLng;
        }

        // Getters and Setters
        public BigDecimal getAmount() {
            return amount;
        }

        public void setAmount(BigDecimal amount) {
            this.amount = amount;
        }

        public String getPaymentMethod() {
            return paymentMethod;
        }

        public void setPaymentMethod(String paymentMethod) {
            this.paymentMethod = paymentMethod;
        }

        public Double getGpsLat() {
            return gpsLat;
        }

        public void setGpsLat(Double gpsLat) {
            this.gpsLat = gpsLat;
        }

        public Double getGpsLng() {
            return gpsLng;
        }

        public void setGpsLng(Double gpsLng) {
            this.gpsLng = gpsLng;
        }
    }
}
