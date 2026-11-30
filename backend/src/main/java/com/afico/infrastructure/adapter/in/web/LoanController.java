package com.afico.infrastructure.adapter.in.web;

import com.afico.application.dto.request.CreateLoanRequest;
import com.afico.application.dto.request.ProcessPaymentRequest;
import com.afico.application.dto.response.LoanResponse;
import com.afico.application.port.in.CreateLoanUseCase;
import com.afico.application.port.in.LoadLoanUseCase;
import com.afico.application.port.in.ProcessPaymentUseCase;
import com.afico.application.port.in.RefinanceLoanUseCase;
import com.afico.application.port.out.LoadClientPort;
import com.afico.domain.model.Loan;
import com.afico.infrastructure.adapters.out.persistence.repository.LoanRepository;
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
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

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
@RequiredArgsConstructor
@Tag(name = "Préstamos", description = "Endpoints para creación, recuperación y procesamiento de pagos de préstamos")
public class LoanController {

    private final CreateLoanUseCase createLoanUseCase;
    private final LoadLoanUseCase loadLoanUseCase;
    private final ProcessPaymentUseCase processPaymentUseCase;
    private final RefinanceLoanUseCase refinanceLoanUseCase;
    private final LoadClientPort loadClientPort;
    private final LoanRepository loanRepository;
    private final com.afico.infrastructure.repository.UserRepository userRepository;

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
            Long clientId = Long.parseLong(request.getClientId());
            Loan createdLoan = createLoanUseCase.createLoan(
                    clientId,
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
    @GetMapping
    @Operation(summary = "Listar préstamos", description = "Obtiene préstamos activos")
    public ResponseEntity<List<SimpleLoanResponse>> listLoans(@RequestParam(required = false) Long clientId) {
        log.debug("Fetching loans (clientId={})", clientId);
        List<com.afico.infrastructure.adapters.out.persistence.entity.Loan> loans = clientId != null
                ? loanRepository.findByClientId(clientId)
                : loanRepository.findByStatus("ACTIVE");
        List<SimpleLoanResponse> response = loans.stream()
            .map(this::toSimpleLoanResponse)
            .collect(Collectors.toList());
        return ResponseEntity.ok(response);
    }

    /**
     * Prestamos del cliente dueño del magic link (portal publico; el token UUID es la credencial)
     */
    @GetMapping("/by-magic-link/{token}")
    @Operation(summary = "Prestamos del cliente por Magic Link")
    public ResponseEntity<List<SimpleLoanResponse>> loansByMagicLink(@PathVariable String token) {
        UUID tokenUuid;
        try {
            tokenUuid = UUID.fromString(token);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().build();
        }
        return loadClientPort.loadClientByMagicLinkToken(tokenUuid)
                .map(client -> loanRepository.findByClientId(client.getId()).stream()
                        .map(this::toSimpleLoanResponse)
                        .collect(Collectors.toList()))
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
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
    public ResponseEntity<Object> processPayment(@PathVariable String loanId,
                                                 @RequestBody @Valid ProcessPaymentRequest request,
                                                 org.springframework.security.core.Authentication authentication) {
        log.info("Processing payment for loanId: {}, amount: {}", loanId, request.getAmount());
        try {
            Long id = Long.parseLong(loanId);
            java.util.UUID collectorId = userRepository.findByEmail(authentication.getName())
                    .orElseThrow(() -> new IllegalArgumentException("Authenticated user not found"))
                    .getId();
            processPaymentUseCase.processPayment(id, request, collectorId);
            return ResponseEntity.status(HttpStatus.CREATED).build();
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().build();
        } catch (Exception e) {
            log.error("Payment processing failed", e);
            throw e;
        }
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
    public ResponseEntity<LoanResponse> refinanceLoan(@PathVariable String loanId) {
        log.info("Refinancing loan with ID: {}", loanId);
        try {
            Long id = Long.parseLong(loanId);
            Loan refinanced = refinanceLoanUseCase.refinanceLoan(id);
            return ResponseEntity.status(HttpStatus.CREATED).body(mapLoanToResponse(refinanced));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().build();
        } catch (Exception e) {
            log.error("Refinance failed", e);
            throw e;
        }
    }

    // ==================== Helper Methods ====================

    /**
     * Maps a Loan domain model to a LoanResponse DTO
     *
     * @param loan The loan domain entity
     * @return LoanResponse DTO ready for REST response
     */
    private LoanResponse mapLoanToResponse(Loan loan) {
        String clientName = null;
        String clientAddress = null;
        if (loan.getClientId() != null) {
            var clientOpt = loadClientPort.loadClientById(loan.getClientId());
            clientName = clientOpt.map(c -> c.getFullName() != null ? c.getFullName() : c.getPhoneNumber()).orElse(null);
            clientAddress = clientOpt.map(c -> c.getAddress()).orElse(null);
        }
        return LoanResponse.builder()
                .id(loan.getId() != null ? loan.getId().toString() : null)
                .clientId(loan.getClientId() != null ? loan.getClientId().toString() : null)
                .clientName(clientName)
                .clientAddress(clientAddress)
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
                .previousLoanId(loan.getPreviousLoanId() != null ? loan.getPreviousLoanId().toString() : null)
                .rolloverBalance(loan.getRolloverBalance())
                .rolloverDate(loan.getRolloverDate())
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .version(1)
                .build();
    }

    private SimpleLoanResponse toSimpleLoanResponse(com.afico.infrastructure.adapters.out.persistence.entity.Loan l) {
        SimpleLoanResponse response = new SimpleLoanResponse();
        response.setId(l.getId().toString());
        response.setLoanCode(l.getLoanCode());
        response.setClientId(l.getClient() != null ? l.getClient().getId().toString() : null);
        response.setAmount(l.getAmount() != null ? l.getAmount().doubleValue() : 0);
        response.setInterestRate(l.getInterestRate() != null ? l.getInterestRate().doubleValue() : 0);
        response.setTotalAmount(l.getTotalAmount() != null ? l.getTotalAmount().doubleValue() : 0);
        response.setPaidAmount(l.getPaidAmount() != null ? l.getPaidAmount().doubleValue() : 0);
        response.setBalance(l.getBalance() != null ? l.getBalance().doubleValue() : 0);
        response.setPaymentFrequency(l.getPaymentFrequency());
        response.setPaymentAmount(l.getPaymentAmount() != null ? l.getPaymentAmount().doubleValue() : 0);
        response.setStartDate(l.getStartDate());
        response.setDueDate(l.getDueDate());
        response.setStatus(l.getStatus());
        response.setPaymentStatus(l.getPaymentStatus());
        response.setCreatedAt(l.getCreatedAt() != null ? l.getCreatedAt().toString() : null);
        return response;
    }

}

@lombok.Data
@lombok.NoArgsConstructor
@lombok.AllArgsConstructor
class SimpleLoanResponse {
    private String id;
    private String loanCode;
    private String clientId;
    private Double amount;
    private Double interestRate;
    private Double totalAmount;
    private Double paidAmount;
    private Double balance;
    private String paymentFrequency;
    private Double paymentAmount;
    private LocalDate startDate;
    private LocalDate dueDate;
    private String status;
    private String paymentStatus;
    private String createdAt;}