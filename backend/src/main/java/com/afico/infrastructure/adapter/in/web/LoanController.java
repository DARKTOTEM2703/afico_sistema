package com.afico.infrastructure.adapter.in.web;

import com.afico.application.dto.LoanConditions;
import com.afico.application.port.out.BusinessCalendar;
import com.afico.domain.service.LoanService;
import com.afico.infrastructure.service.DelinquencyRanges;
import com.afico.application.dto.request.CreateLoanRequest;
import com.afico.application.port.in.CreateLoanUseCase;
import com.afico.application.port.in.RefinanceLoanUseCase;
import com.afico.domain.exception.BusinessRuleException;
import com.afico.domain.exception.ResourceNotFoundException;
import com.afico.domain.model.User;
import com.afico.infrastructure.adapter.in.web.dto.LoanView;
import com.afico.infrastructure.adapter.out.persistence.repository.UserRepository;
import com.afico.infrastructure.adapter.out.persistence.entity.Loan;
import com.afico.infrastructure.adapter.out.persistence.repository.LoanRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.afico.infrastructure.service.LoanFinanceService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Operaciones que modifican préstamos; las consultas están en {@link LoanApiController}.
 * Otorgar, refinanciar y asignar es de oficina: un cobrador no puede crear deuda.
 */
@RestController
@RequestMapping("/api/v1/loans")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'GERENTE', 'OPERADOR')")
@Tag(name = "Préstamos", description = "Alta, refinanciamiento y asignación")
public class LoanController {

    private final CreateLoanUseCase createLoan;
    private final RefinanceLoanUseCase refinanceLoan;
    private final com.afico.infrastructure.security.CurrentUser currentUser;
    private final LoanRepository loans;
    private final UserRepository users;
    private final LoanFinanceService finance;
    private final BusinessCalendar calendar;
    private final com.afico.application.dto.FirstPaymentLimit firstPaymentLimit;
    private final DelinquencyRanges ranges;
    private final LoanService loanService;
    private final com.afico.infrastructure.service.LoanRequestRegistry requests;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    @Operation(summary = "Otorgar un préstamo", description = "Genera el cronograma de cuotas (sin domingos si es diario)")
    public LoanView create(@Valid @RequestBody CreateLoanRequest request) {
        UUID requestId = request.getRequestId();
        if (requestId != null) {
            var existing = requests.claim(requestId, request.fingerprint());
            if (existing.isPresent()) {
                return view(existing.get());
            }
        }
        if (request.getCollectorId() != null) {
            requireActiveCollector(request.getCollectorId());
        }
        // La anotación del DTO compara contra el reloj real; con la fecha adelantada manda la fecha de negocio
        if (request.getStartDate() != null && request.getStartDate().isBefore(calendar.today())) {
            throw new BusinessRuleException("La fecha del primer pago no puede ser anterior a " + calendar.today());
        }
        var created = createLoan.createLoan(Long.valueOf(request.getClientId()), request.conditions(),
                request.getStartDate(), request.getCollectorId());
        if (requestId != null) {
            requests.completed(requestId, created.getId());
        }
        return view(created.getId());
    }

    /** La misma fórmula y el mismo calendario que el alta: la pantalla no calcula nada por su cuenta. */
    @PostMapping("/preview")
    @Operation(summary = "Calcular un préstamo antes de otorgarlo (no guarda nada)")
    public Quote preview(@Valid @RequestBody QuoteRequest request) {
        LoanConditions c = LoanConditions.of(request.principalAmount(), request.interestRate(), request.frequency(),
                request.interestMethod(), request.numberOfInstallments(), request.termMonths());
        var loan = new com.afico.domain.model.Loan(0L, c.principal(), c.interestRate(), c.frequency(),
                c.installments(), c.firstPayment(request.startDate(), calendar.today(), firstPaymentLimit.days()),
                c.method());
        var schedule = loanService.generateAmortizationSchedule(loan);
        return new Quote(c.method().name(), c.installments(), loan.getInstallmentAmount(),
                schedule.get(schedule.size() - 1).getTotalAmount(), loan.getTotalInterest(),
                loan.getTotalPayableAmount(), schedule.get(0).getDueDate(), loan.getEndDate(),
                LoanFinanceService.explain(c.method(), c.principal(), c.interestRate(), c.frequency(),
                        loan.getTotalInterest()));
    }

    public record QuoteRequest(@NotNull @DecimalMin("100.00") @DecimalMax("100000.00") BigDecimal principalAmount,
                               @NotNull @DecimalMin("0.0") @DecimalMax("100.0") BigDecimal interestRate,
                               @NotNull @Pattern(regexp = "DAILY|WEEKLY|BIWEEKLY|MONTHLY") String frequency,
                               @Pattern(regexp = "AMORTIZED|FLAT") String interestMethod,
                               @Min(1) @Max(360) Integer termMonths, @Min(1) @Max(365) Integer numberOfInstallments,
                               LocalDate startDate) {
    }

    public record Quote(String interestMethod, int installments, BigDecimal installmentAmount,
                        BigDecimal lastInstallmentAmount, BigDecimal totalInterest, BigDecimal totalPayable,
                        LocalDate firstDueDate, LocalDate lastDueDate, String explanation) {
    }

    @PostMapping("/{loanId}/refinance")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN', 'GERENTE')")
    @Transactional
    @Operation(summary = "Refinanciar", description = "Cierra el préstamo y abre uno nuevo por el saldo pendiente")
    public LoanView refinance(@PathVariable Long loanId, Authentication authentication) {
        return view(refinanceLoan.refinanceLoan(loanId, currentUser.from(authentication).getId()).getId());
    }

    @PutMapping("/{loanId}/collector")
    @Transactional
    @Operation(summary = "Asignar cobrador", description = "collectorId null deja el préstamo sin asignar")
    public LoanView assignCollector(@PathVariable Long loanId, @RequestBody AssignCollectorRequest request) {
        Loan loan = loans.findByIdForUpdate(loanId)
                .orElseThrow(() -> new ResourceNotFoundException("Préstamo no encontrado"));
        loan.setCollector(request.collectorId() == null ? null : requireActiveCollector(request.collectorId()));
        loans.flush();
        return LoanView.of(loan, calendar.today(), finance.summary(loan), ranges.current());
    }

    private User requireActiveCollector(UUID id) {
        User user = users.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Cobrador no encontrado"));
        if (user.getRole() != User.UserRole.COBRADOR || user.getStatus() != User.UserStatus.ACTIVE) {
            throw new BusinessRuleException("El usuario no es un cobrador activo");
        }
        return user;
    }

    private LoanView view(Long id) {
        loans.flush();
        var loan = loans.findDetailById(id).orElseThrow();
        return LoanView.of(loan, calendar.today(), finance.summary(loan), ranges.current());
    }

    public record AssignCollectorRequest(UUID collectorId) {
    }
}
