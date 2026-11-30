package com.afico.api.controller;

import com.afico.domain.model.User;
import com.afico.infrastructure.adapters.out.persistence.entity.Loan;
import com.afico.infrastructure.adapters.out.persistence.repository.LoanRepository;
import com.afico.infrastructure.repository.UserRepository;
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
    private UserRepository userRepository;
    
    /**
     * Listar todos los préstamos
     */
    @GetMapping
    @Operation(summary = "List all loans", description = "Get all loans in the system")
    public ResponseEntity<List<LoanResponse>> getAllLoans() {
        List<Loan> loans = loanRepository.findAll();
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
    public ResponseEntity<LoanResponse> getLoanById(@PathVariable Long id) {
        return loanRepository.findById(id)
            .map(loan -> ResponseEntity.ok(toLoanResponse(loan)))
            .orElse(ResponseEntity.notFound().build());
    }
    
    /**
     * Buscar préstamos por estado
     */
    @GetMapping("/status/{status}")
    @Operation(summary = "Find loans by status", description = "Filter loans by status")
    public ResponseEntity<List<LoanResponse>> getLoansByStatus(@PathVariable String status) {
        List<Loan> loans = loanRepository.findByStatus(status.toUpperCase());
        List<LoanResponse> response = loans.stream()
            .map(this::toLoanResponse)
            .collect(Collectors.toList());
        return ResponseEntity.ok(response);
    }
    
    /**
     * Préstamos activos
     */
    @GetMapping("/active")
    @Operation(summary = "Get active loans", description = "List all active loans")
    public ResponseEntity<List<LoanResponse>> getActiveLoans() {
        List<Loan> loans = loanRepository.findByStatus("ACTIVE");
        List<LoanResponse> response = loans.stream()
            .map(this::toLoanResponse)
            .collect(Collectors.toList());
        return ResponseEntity.ok(response);
    }
    
    /**
     * Préstamos vencidos
     */
    @GetMapping("/overdue")
    @Operation(summary = "Get overdue loans", description = "List loans with overdue payments")
    public ResponseEntity<List<LoanResponse>> getOverdueLoans() {
        List<Loan> loans = loanRepository.findOverdueLoans(LocalDate.now());
        List<LoanResponse> response = loans.stream()
            .map(this::toLoanResponse)
            .collect(Collectors.toList());
        return ResponseEntity.ok(response);
    }
    
    /**
     * Estadísticas de préstamos
     */
    @GetMapping("/stats")
    @Operation(summary = "Loan statistics", description = "Get loan statistics")
    public ResponseEntity<Map<String, Object>> getLoanStats() {
        List<Loan> allLoans = loanRepository.findAll();
        List<Loan> activeLoans = loanRepository.findByStatus("ACTIVE");
        long overdueCount = loanRepository.countOverdueLoans();
        
        BigDecimal totalAmount = allLoans.stream()
            .map(Loan::getTotalAmount)
            .filter(Objects::nonNull)
            .reduce(BigDecimal.ZERO, BigDecimal::add);
            
        BigDecimal totalBalance = activeLoans.stream()
            .map(Loan::getBalance)
            .filter(Objects::nonNull)
            .reduce(BigDecimal.ZERO, BigDecimal::add);
        
        Map<String, Object> stats = new HashMap<>();
        stats.put("totalLoans", allLoans.size());
        stats.put("activeLoans", activeLoans.size());
        stats.put("overdueLoans", overdueCount);
        stats.put("totalAmountLent", totalAmount);
        stats.put("totalOutstandingBalance", totalBalance);
        
        return ResponseEntity.ok(stats);
    }
    
    /**
     * Dashboard - Estadísticas consolidadas para el dashboard principal
     */
    @GetMapping("/dashboard")
    @Operation(summary = "Dashboard stats", description = "Get consolidated dashboard statistics")
    public ResponseEntity<Map<String, Object>> getDashboardStats() {
        List<Loan> allLoans = loanRepository.findAll();
        List<Loan> activeLoans = loanRepository.findByStatus("ACTIVE");
        long overdueCount = loanRepository.countOverdueLoans();
        
        // Capital colocado (suma de montos de préstamos activos)
        BigDecimal capitalColocado = activeLoans.stream()
            .map(Loan::getAmount)
            .filter(Objects::nonNull)
            .reduce(BigDecimal.ZERO, BigDecimal::add);
            
        // Saldo pendiente total
        BigDecimal saldoPendiente = activeLoans.stream()
            .map(Loan::getBalance)
            .filter(Objects::nonNull)
            .reduce(BigDecimal.ZERO, BigDecimal::add);
            
        // Monto recuperado (pagos realizados)
        BigDecimal montoRecuperado = activeLoans.stream()
            .map(Loan::getPaidAmount)
            .filter(Objects::nonNull)
            .reduce(BigDecimal.ZERO, BigDecimal::add);
        
        // Tasa de recuperación
        BigDecimal tasaRecuperacion = BigDecimal.ZERO;
        BigDecimal totalAmount = activeLoans.stream()
            .map(Loan::getTotalAmount)
            .filter(Objects::nonNull)
            .reduce(BigDecimal.ZERO, BigDecimal::add);
        if (totalAmount.compareTo(BigDecimal.ZERO) > 0) {
            tasaRecuperacion = montoRecuperado.multiply(new BigDecimal("100"))
                .divide(totalAmount, 2, java.math.RoundingMode.HALF_UP);
        }
        
        // Obtener cobradores activos
        long cobradoresActivos = userRepository.countActiveUsersByRole(User.UserRole.COBRADOR);
        
        Map<String, Object> dashboard = new HashMap<>();
        dashboard.put("capitalColocado", capitalColocado);
        dashboard.put("prestamosActivos", activeLoans.size());
        dashboard.put("saldoPendiente", saldoPendiente);
        dashboard.put("morosos", overdueCount);
        dashboard.put("tasaRecuperacion", tasaRecuperacion);
        dashboard.put("cobradoresActivos", cobradoresActivos);
        dashboard.put("pagosHoy", 0); // Se puede obtener de PaymentRepository
        dashboard.put("montoRecuperadoHoy", BigDecimal.ZERO);
        
        return ResponseEntity.ok(dashboard);
    }
    
    // Helper method
    private LoanResponse toLoanResponse(Loan loan) {
        LoanResponse response = new LoanResponse();
        response.setId(loan.getId().toString());
        response.setLoanCode(loan.getLoanCode());
        response.setClientId(loan.getClient() != null ? loan.getClient().getId().toString() : null);
        response.setClientName(loan.getClient() != null ? loan.getClient().getFullName() : null);
        response.setAmount(loan.getAmount());
        response.setTotalAmount(loan.getTotalAmount());
        response.setBalance(loan.getBalance());
        response.setPaidAmount(loan.getPaidAmount());
        response.setInterestRate(loan.getInterestRate());
        response.setPaymentFrequency(loan.getPaymentFrequency());
        response.setPaymentAmount(loan.getPaymentAmount());
        response.setStartDate(loan.getStartDate() != null ? loan.getStartDate().toString() : null);
        response.setDueDate(loan.getDueDate() != null ? loan.getDueDate().toString() : null);
        response.setNextPaymentDate(loan.getNextPaymentDate() != null ? loan.getNextPaymentDate().toString() : null);
        response.setStatus(loan.getStatus());
        response.setPaymentStatus(loan.getPaymentStatus());
        response.setDaysOverdue(loan.getDaysOverdue() != null ? loan.getDaysOverdue() : 0);
        return response;
    }
    
    // DTO
    public static class LoanResponse {
        private String id;
        private String loanCode;
        private String clientId;
        private String clientName;
        private BigDecimal amount;
        private BigDecimal totalAmount;
        private BigDecimal balance;
        private BigDecimal paidAmount;
        private BigDecimal interestRate;
        private String paymentFrequency;
        private BigDecimal paymentAmount;
        private String startDate;
        private String dueDate;
        private String nextPaymentDate;
        private String status;
        private String paymentStatus;
        private int daysOverdue;
        
        // Getters and setters
        public String getId() { return id; }
        public void setId(String id) { this.id = id; }
        public String getLoanCode() { return loanCode; }
        public void setLoanCode(String loanCode) { this.loanCode = loanCode; }
        public String getClientId() { return clientId; }
        public void setClientId(String clientId) { this.clientId = clientId; }
        public String getClientName() { return clientName; }
        public void setClientName(String clientName) { this.clientName = clientName; }
        public BigDecimal getAmount() { return amount; }
        public void setAmount(BigDecimal amount) { this.amount = amount; }
        public BigDecimal getTotalAmount() { return totalAmount; }
        public void setTotalAmount(BigDecimal totalAmount) { this.totalAmount = totalAmount; }
        public BigDecimal getBalance() { return balance; }
        public void setBalance(BigDecimal balance) { this.balance = balance; }
        public BigDecimal getPaidAmount() { return paidAmount; }
        public void setPaidAmount(BigDecimal paidAmount) { this.paidAmount = paidAmount; }
        public BigDecimal getInterestRate() { return interestRate; }
        public void setInterestRate(BigDecimal interestRate) { this.interestRate = interestRate; }
        public String getPaymentFrequency() { return paymentFrequency; }
        public void setPaymentFrequency(String paymentFrequency) { this.paymentFrequency = paymentFrequency; }
        public BigDecimal getPaymentAmount() { return paymentAmount; }
        public void setPaymentAmount(BigDecimal paymentAmount) { this.paymentAmount = paymentAmount; }
        public String getStartDate() { return startDate; }
        public void setStartDate(String startDate) { this.startDate = startDate; }
        public String getDueDate() { return dueDate; }
        public void setDueDate(String dueDate) { this.dueDate = dueDate; }
        public String getNextPaymentDate() { return nextPaymentDate; }
        public void setNextPaymentDate(String nextPaymentDate) { this.nextPaymentDate = nextPaymentDate; }
        public String getStatus() { return status; }
        public void setStatus(String status) { this.status = status; }
        public String getPaymentStatus() { return paymentStatus; }
        public void setPaymentStatus(String paymentStatus) { this.paymentStatus = paymentStatus; }
        public int getDaysOverdue() { return daysOverdue; }
        public void setDaysOverdue(int daysOverdue) { this.daysOverdue = daysOverdue; }
    }
}
