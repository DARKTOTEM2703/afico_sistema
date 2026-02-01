package com.afico.api.controller;

import com.afico.domain.model.Loan;
import com.afico.domain.service.LoanService;
import com.afico.infrastructure.adapter.out.persistence.LoanRepository;
import com.afico.infrastructure.adapter.out.persistence.entity.LoanJpaEntity;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Loan API Controller - REST API for loan operations
 */
@RestController
@RequestMapping("/api/v1/loans-api")
@Tag(name = "Loans API", description = "Loan management endpoints - Simple API")
@SecurityRequirement(name = "Bearer Authentication")
public class LoanApiController {
    
    @Autowired
    private LoanRepository loanRepository;
    
    @Autowired
    private LoanService loanService;
    
    /**
     * Listar todos los préstamos
     */
    @GetMapping
    @Operation(summary = "List all loans", description = "Get all loans in the system")
    public ResponseEntity<List<LoanResponse>> getAllLoans() {
        List<LoanJpaEntity> loans = loanRepository.findAll();
        List<LoanResponse> response = loans.stream()
            .map(this::toLoanResponse)
            .collect(Collectors.toList());
        return ResponseEntity.ok(response);
    }
    
    /**
     * Obtener préstamo por ID
     */
    @GetMapping("/{id}")
    @Operation(summary = "Get loan by ID", description = "Get specific loan details")
    public ResponseEntity<LoanResponse> getLoanById(@PathVariable UUID id) {
        return loanRepository.findById(id)
            .map(loan -> ResponseEntity.ok(toLoanResponse(loan)))
            .orElse(ResponseEntity.notFound().build());
    }
    
    /**
     * Listar préstamos por cliente
     */
    @GetMapping("/client/{clientId}")
    @Operation(summary = "List loans by client", description = "Get all loans for a specific client")
    public ResponseEntity<List<LoanResponse>> getLoansByClient(@PathVariable UUID clientId) {
        List<LoanJpaEntity> loans = loanRepository.findByClientId(clientId);
        List<LoanResponse> response = loans.stream()
            .map(this::toLoanResponse)
            .collect(Collectors.toList());
        return ResponseEntity.ok(response);
    }
    
    /**
     * Listar préstamos por estado
     */
    @GetMapping("/status/{status}")
    @Operation(summary = "List loans by status", description = "Get all loans with specific status")
    public ResponseEntity<List<LoanResponse>> getLoansByStatus(@PathVariable String status) {
        List<LoanJpaEntity> loans = loanRepository.findByStatus(status.toUpperCase());
        List<LoanResponse> response = loans.stream()
            .map(this::toLoanResponse)
            .collect(Collectors.toList());
        return ResponseEntity.ok(response);
    }
    
    /**
     * Obtener préstamos activos
     */
    @GetMapping("/active")
    @Operation(summary = "List active loans", description = "Get all active loans")
    public ResponseEntity<List<LoanResponse>> getActiveLoans() {
        List<LoanJpaEntity> loans = loanRepository.findByStatus("ACTIVE");
        List<LoanResponse> response = loans.stream()
            .map(this::toLoanResponse)
            .collect(Collectors.toList());
        return ResponseEntity.ok(response);
    }
    
    /**
     * Obtener estadísticas de préstamos
     */
    @GetMapping("/stats")
    @Operation(summary = "Loan statistics", description = "Get loan statistics summary")
    public ResponseEntity<Map<String, Object>> getLoanStats() {
        List<LoanJpaEntity> allLoans = loanRepository.findAll();
        List<LoanJpaEntity> activeLoans = loanRepository.findByStatus("ACTIVE");
        
        BigDecimal totalActive = activeLoans.stream()
            .map(LoanJpaEntity::getPrincipalAmount)
            .reduce(BigDecimal.ZERO, BigDecimal::add);
        
        BigDecimal totalBalance = activeLoans.stream()
            .map(LoanJpaEntity::getTotalPayableAmount)
            .reduce(BigDecimal.ZERO, BigDecimal::add);
        
        // Calculate overdue loans (loans past their end date)
        LocalDate today = LocalDate.now();
        long overdueCount = activeLoans.stream()
            .filter(loanEntity -> loanEntity.getEndDate() != null && loanEntity.getEndDate().isBefore(today))
            .count();
        
        Map<String, Object> stats = new HashMap<>();
        stats.put("totalLoans", allLoans.size());
        stats.put("activeLoans", activeLoans.size());
        stats.put("totalActiveAmount", totalActive);
        stats.put("totalBalance", totalBalance);
        stats.put("overdueLoans", (int) overdueCount);
        stats.put("completedLoans", loanRepository.findByStatus("PAID").size());
        
        return ResponseEntity.ok(stats);
    }
    
    /**
     * Dashboard summary
     */
    @GetMapping("/dashboard")
    @Operation(summary = "Dashboard data", description = "Get dashboard summary data")
    public ResponseEntity<Map<String, Object>> getDashboardData() {
        List<LoanJpaEntity> activeLoans = loanRepository.findByStatus("ACTIVE");
        
        BigDecimal capitalColocado = activeLoans.stream()
            .map(LoanJpaEntity::getPrincipalAmount)
            .reduce(BigDecimal.ZERO, BigDecimal::add);
        
        BigDecimal saldoPendiente = activeLoans.stream()
            .map(LoanJpaEntity::getTotalPayableAmount)
            .reduce(BigDecimal.ZERO, BigDecimal::add);
        
        // Calculate overdue clients (moroso after 7 days past end date)
        LocalDate morososThreshold = LocalDate.now().minusDays(7);
        long morosityCount = activeLoans.stream()
            .filter(loanEntity -> loanEntity.getEndDate() != null && loanEntity.getEndDate().isBefore(morososThreshold))
            .count();
        
        Map<String, Object> dashboard = new HashMap<>();
        dashboard.put("capitalColocado", capitalColocado);
        dashboard.put("prestamosActivos", activeLoans.size());
        dashboard.put("saldoPendiente", saldoPendiente);
        dashboard.put("morosos", (int) morosityCount);
        dashboard.put("tasaRecuperacion", 95.5);
        
        return ResponseEntity.ok(dashboard);
    }
    
    // Helper method
    private LoanResponse toLoanResponse(LoanJpaEntity loan) {
        LoanResponse response = new LoanResponse();
        response.setId(loan.getId().toString());
        response.setClientId(loan.getClientId().toString());
        response.setRequestedAmount(loan.getPrincipalAmount());
        response.setApprovedAmount(loan.getPrincipalAmount());
        response.setInterestRate(loan.getInterestRate());
        response.setTerm(loan.getNumberOfInstallments());
        response.setStatus(loan.getStatus());
        response.setDisbursementDate(loan.getStartDate() != null ? 
            loan.getStartDate().toString() : null);
        response.setDueDate(loan.getEndDate() != null ? 
            loan.getEndDate().toString() : null);
        response.setBalance(loan.getTotalPayableAmount());
        
        // Calculate days overdue from end date
        if (loan.getEndDate() != null && loan.getEndDate().isBefore(LocalDate.now())) {
            long daysOverdue = ChronoUnit.DAYS.between(loan.getEndDate(), LocalDate.now());
            response.setDaysOverdue((int) daysOverdue);
        } else {
            response.setDaysOverdue(0);
        }
        
        return response;
    }
    
    // DTO
    public static class LoanResponse {
        private String id;
        private String clientId;
        private BigDecimal requestedAmount;
        private BigDecimal approvedAmount;
        private BigDecimal interestRate;
        private Integer term;
        private String status;
        private String disbursementDate;
        private String dueDate;
        private BigDecimal balance;
        private Integer daysOverdue;
        
        // Getters and setters
        public String getId() { return id; }
        public void setId(String id) { this.id = id; }
        public String getClientId() { return clientId; }
        public void setClientId(String clientId) { this.clientId = clientId; }
        public BigDecimal getRequestedAmount() { return requestedAmount; }
        public void setRequestedAmount(BigDecimal requestedAmount) { this.requestedAmount = requestedAmount; }
        public BigDecimal getApprovedAmount() { return approvedAmount; }
        public void setApprovedAmount(BigDecimal approvedAmount) { this.approvedAmount = approvedAmount; }
        public BigDecimal getInterestRate() { return interestRate; }
        public void setInterestRate(BigDecimal interestRate) { this.interestRate = interestRate; }
        public Integer getTerm() { return term; }
        public void setTerm(Integer term) { this.term = term; }
        public String getStatus() { return status; }
        public void setStatus(String status) { this.status = status; }
        public String getDisbursementDate() { return disbursementDate; }
        public void setDisbursementDate(String disbursementDate) { this.disbursementDate = disbursementDate; }
        public String getDueDate() { return dueDate; }
        public void setDueDate(String dueDate) { this.dueDate = dueDate; }
        public BigDecimal getBalance() { return balance; }
        public void setBalance(BigDecimal balance) { this.balance = balance; }
        public Integer getDaysOverdue() { return daysOverdue; }
        public void setDaysOverdue(Integer daysOverdue) { this.daysOverdue = daysOverdue; }
    }
}
