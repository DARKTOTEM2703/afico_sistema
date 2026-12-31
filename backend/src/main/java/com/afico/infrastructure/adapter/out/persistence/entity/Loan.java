package com.afico.infrastructure.adapter.out.persistence.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import com.afico.domain.model.User;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "loans")
public class Loan {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "loan_code", unique = true, nullable = false, length = 20)
    private String loanCode;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "client_id", nullable = false)
    private Client client;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "collector_id")
    private User collector;

    @Column(name = "amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal amount;

    @Column(name = "interest_rate", nullable = false, precision = 5, scale = 2)
    private BigDecimal interestRate;

    /** Interés pactado que no se cobra por haber liquidado o refinanciado antes. */
    @Builder.Default
    @Column(name = "interest_not_charged", nullable = false, precision = 15, scale = 2)
    private BigDecimal interestNotCharged = BigDecimal.ZERO;

    @Column(name = "total_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal totalAmount;

    @Column(name = "paid_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal paidAmount;

    @Column(name = "balance", nullable = false, precision = 15, scale = 2)
    private BigDecimal balance;

    @Column(name = "payment_frequency", length = 20)
    private String paymentFrequency; // DAILY, WEEKLY, BIWEEKLY, MONTHLY

    @Column(name = "payment_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal paymentAmount;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "due_date", nullable = false)
    private LocalDate dueDate;

    @Column(name = "last_payment_date")
    private LocalDate lastPaymentDate;

    @Column(name = "next_payment_date")
    private LocalDate nextPaymentDate;

    @Column(name = "days_overdue")
    private Integer daysOverdue;

    @Column(name = "status", length = 20)
    private String status; // PENDING, ACTIVE, PAID, OVERDUE, DEFAULTED, CANCELLED

    @Column(name = "payment_status", length = 20)
    private String paymentStatus; // AL_CORRIENTE, ATRASADO, MUY_ATRASADO, PROLONGADO

    @Column(name = "notes", columnDefinition = "TEXT")
    private String notes;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Column(name = "created_by")
    private java.util.UUID createdBy;

    /** AMORTIZED (cuota fija sobre saldos, tasa anual) o FLAT (cargo fijo sobre el capital). */
    @Builder.Default
    @Column(name = "interest_method", nullable = false, length = 12)
    private String interestMethod = "FLAT";

    @Column(name = "term_months")
    private Integer termMonths;

    /** Fecha de negocio en que se otorgó; null en préstamos anteriores a V19. */
    @Column(name = "granted_on")
    private LocalDate grantedOn;

    @Column(name = "number_of_installments")
    private Integer numberOfInstallments;

    @Column(name = "previous_loan_id")
    private Long previousLoanId;

    @Column(name = "end_date")
    private LocalDate endDate;

    @Column(name = "rollover_balance", precision = 12, scale = 2)
    private BigDecimal rolloverBalance;

    @Column(name = "rollover_date")
    private LocalDate rolloverDate;

    /** Saldo a favor: dinero recibido que aún no se aplica a ninguna cuota. */
    @Builder.Default
    @Column(name = "advance_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal advanceAmount = BigDecimal.ZERO;

    @Column(name = "advance_consent_reference", length = 200)
    private String advanceConsentReference;

    @Column(name = "advance_consent_recorded_by")
    private java.util.UUID advanceConsentRecordedBy;

    @Column(name = "advance_consent_recorded_at")
    private LocalDateTime advanceConsentRecordedAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
        if (status == null) {
            status = "ACTIVE";
        }
        if (paymentStatus == null) {
            paymentStatus = "AL_CORRIENTE";
        }
        if (paidAmount == null) {
            paidAmount = BigDecimal.ZERO;
        }
        if (daysOverdue == null) {
            daysOverdue = 0;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
