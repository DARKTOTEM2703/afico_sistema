package com.afico.infrastructure.adapter.in.web;

import com.afico.application.dto.PayoffCommand;
import com.afico.application.port.in.ProcessPaymentUseCase;
import com.afico.application.usecase.AdjustmentService;
import com.afico.domain.service.LoanLedger;
import com.afico.infrastructure.service.MoratoryTermsService;
import com.afico.domain.exception.ResourceNotFoundException;
import com.afico.domain.model.LoanAdjustment;
import com.afico.domain.model.MoratoryTerms;
import com.afico.infrastructure.adapter.out.persistence.entity.Loan;
import com.afico.domain.model.User;
import com.afico.infrastructure.adapter.out.persistence.repository.LoanRepository;
import com.afico.infrastructure.adapter.out.persistence.repository.UserRepository;
import com.afico.infrastructure.security.CurrentUser;
import com.afico.infrastructure.service.LoanFinanceService;
import com.afico.infrastructure.service.PortalAccessService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/** Desglose de pagos, condiciones de mora, devoluciones y conciliación de un préstamo. */
@RestController
@RequestMapping("/api/v1/loans")
@RequiredArgsConstructor
@Tag(name = "Finanzas del préstamo")
public class LoanFinanceController {

    private static final String OFFICE = "hasAnyRole('ADMIN', 'GERENTE', 'OPERADOR')";
    private static final String APPROVERS = "hasAnyRole('ADMIN', 'GERENTE')";

    public record PreviewRequest(@NotNull @DecimalMin("0.01") BigDecimal amount) {
    }

    /**
     * Todo lo del contrato es opcional: se puede guardar lo que se tenga; sin estar completo no se cobra mora.
     * effectiveFrom es desde qué día rige (hoy si falta; anterior solo en una corrección hacia atrás).
     */
    public record TermsRequest(@DecimalMin("0") @DecimalMax("999.999999")
                               @Digits(integer = 3, fraction = 6) BigDecimal rate, MoratoryTerms.RatePeriod ratePeriod, Integer dayBasis,
                               MoratoryTerms.Rounding rounding, LocalDate accrualStart,
                               @Size(max = 200) String contractReference, LocalDate effectiveFrom,
                               boolean retroactive, @Size(max = 500) String reason) {
    }

    public record PayoffRequest(@NotNull @PositiveOrZero BigDecimal amount, String paymentMethod, UUID temporaryId,
                                @Size(max = 500) String notes) {
    }

    public record PayoffView(boolean duplicate, Long paymentId, String paymentCode, BigDecimal amount,
                             BigDecimal interestNotCharged, BigDecimal newBalance, String loanStatus) {
    }

    public record ConsentRequest(@NotBlank @Size(max = 200) String reference) {
    }

    public record AdjustmentRequest(@NotNull LoanAdjustment.Type type, Long paymentId,
                                    @NotNull @DecimalMin("0.01") BigDecimal amount,
                                    @Size(max = 500) String reason) {
    }

    /** @param cashDeliveredBy obligatorio al autorizar la devolución de un pago */
    public record AuthorizeRequest(LoanAdjustment.CashSource cashDeliveredBy) {
    }

    public record NoteRequest(@Size(max = 500) String note) {
    }

    public record ExecutionRequest(@NotBlank @Size(max = 200) String reference) {
    }

    /** @param mine true si quien consulta la pidió (no puede autorizarla) */
    public record AdjustmentView(Long id, LoanAdjustment.Type type, Long paymentId, BigDecimal amount, String reason,
                                 LoanAdjustment.Status status, String requestedBy, LocalDateTime requestedAt,
                                 String authorizedBy, LocalDateTime authorizedAt, String executedBy,
                                 LocalDateTime executedAt, String reference, String closingNote, boolean mine,
                                 LoanAdjustment.CashSource cashDeliveredBy) {
    }

    private final LoanFinanceService finance;
    private final MoratoryTermsService moratoryTerms;
    private final ProcessPaymentUseCase processPayment;
    private final AdjustmentService adjustments;
    private final LoanRepository loans;
    private final UserRepository users;
    private final PortalAccessService portal;
    private final CurrentUser currentUser;

    @GetMapping("/{id}/finance")
    @Operation(summary = "Saldo, saldo a favor, mora y condiciones del préstamo")
    public LoanFinanceService.Finance finance(@PathVariable Long id, Authentication authentication) {
        accessible(id, authentication);
        var me = currentUser.from(authentication);
        // Los cambios de mora por autorizar, con su motivo y quién los pidió, son asunto de la oficina
        return finance.finance(id, me.getRole() == User.UserRole.COBRADOR ? null : me.getId());
    }

    @GetMapping("/{id}/payoff")
    @PreAuthorize(OFFICE)
    @Operation(summary = "Saldo para liquidar hoy (cuota fija sobre saldos), sin guardar nada")
    public LoanLedger.Payoff payoffQuote(@PathVariable Long id) {
        return finance.payoff(id);
    }

    @PostMapping("/{id}/payoff")
    @PreAuthorize(OFFICE)
    @Operation(summary = "Liquidar hoy: registra el pago y deja de cobrar el interés no generado")
    public PayoffView payOff(@PathVariable Long id, @Valid @RequestBody PayoffRequest request,
                             Authentication authentication) {
        UUID me = currentUser.from(authentication).getId();
        var receipt = processPayment.payOff(new PayoffCommand(id, request.amount(), request.paymentMethod(), me,
                request.temporaryId(), request.notes()));
        var payment = receipt.payment();
        return new PayoffView(receipt.duplicate(), payment == null ? null : payment.getId(),
                payment == null ? null : payment.getPaymentCode(), request.amount(),
                receipt.loan().getInterestNotCharged(), receipt.loan().getOutstandingBalance(),
                receipt.loan().getStatus());
    }

    @PostMapping("/{id}/payment-preview")
    @Operation(summary = "Desglose de un cobro antes de confirmarlo (no guarda nada)")
    public LoanFinanceService.Breakdown preview(@PathVariable Long id, @Valid @RequestBody PreviewRequest request,
                                                Authentication authentication) {
        accessible(id, authentication);
        return finance.preview(id, request.amount());
    }

    @GetMapping("/{id}/payments/{paymentId}/detail")
    @Operation(summary = "A dónde fue cada peso de un pago")
    public LoanFinanceService.Breakdown detail(@PathVariable Long id, @PathVariable Long paymentId,
                                               Authentication authentication) {
        accessible(id, authentication);
        return finance.detail(id, paymentId);
    }

    @GetMapping("/by-magic-link/{token}/payments/{paymentId}/detail")
    @Operation(summary = "Portal: desglose de un pago del cliente")
    public LoanFinanceService.Breakdown portalDetail(@PathVariable String token, @PathVariable Long paymentId) {
        Long clientId = portal.clientFor(token).getId();
        return loans.findByClientIdOrderByCreatedAtDesc(clientId).stream()
                .filter(loan -> finance.hasPayment(loan.getId(), paymentId))
                .findFirst()
                .map(loan -> finance.detail(loan.getId(), paymentId))
                .orElseThrow(() -> new ResourceNotFoundException("Pago no encontrado"));
    }

    @PutMapping("/{id}/moratory-terms")
    @PreAuthorize(APPROVERS)
    @Operation(summary = "Capturar las condiciones de mora del contrato")
    public ResponseEntity<LoanFinanceService.Finance> terms(@PathVariable Long id,
                                                            @Valid @RequestBody TermsRequest request,
                                                            Authentication authentication) {
        UUID me = currentUser.from(authentication).getId();
        boolean applied = moratoryTerms.propose(id, new MoratoryTermsService.Proposal(new MoratoryTerms(null,
                request.rate(), request.ratePeriod(), request.dayBasis(), request.rounding(), request.accrualStart(),
                request.contractReference()), request.effectiveFrom(), request.retroactive(), request.reason()), me);
        // 202: queda pendiente de que otra persona lo autorice
        return ResponseEntity.status(applied ? HttpStatus.OK : HttpStatus.ACCEPTED).body(finance.finance(id, me));
    }

    @GetMapping("/{id}/moratory-terms/changes")
    @PreAuthorize(OFFICE)
    @Operation(summary = "Auditoría de cambios de las condiciones de mora")
    public List<MoratoryTermsService.Change> termsChanges(@PathVariable Long id, Authentication authentication) {
        return moratoryTerms.changes(id, currentUser.from(authentication).getId());
    }

    @PostMapping("/{id}/moratory-terms/changes/{changeId}/authorize")
    @PreAuthorize(APPROVERS)
    public LoanFinanceService.Finance authorizeTerms(@PathVariable Long id, @PathVariable Long changeId,
                                                     Authentication authentication) {
        UUID me = currentUser.from(authentication).getId();
        moratoryTerms.authorize(id, changeId, me);
        return finance.finance(id, me);
    }

    @PostMapping("/{id}/moratory-terms/changes/{changeId}/reject")
    @PreAuthorize(APPROVERS)
    public LoanFinanceService.Finance rejectTerms(@PathVariable Long id, @PathVariable Long changeId,
                                                  @Valid @RequestBody NoteRequest request,
                                                  Authentication authentication) {
        UUID me = currentUser.from(authentication).getId();
        moratoryTerms.reject(id, changeId, me, request.note());
        return finance.finance(id, me);
    }

    @PutMapping("/{id}/advance-consent")
    @PreAuthorize(OFFICE)
    @Operation(summary = "Guardar la evidencia de autorización del cliente sobre su pago adelantado")
    public LoanFinanceService.Finance consent(@PathVariable Long id, @Valid @RequestBody ConsentRequest request,
                                              Authentication authentication) {
        UUID me = currentUser.from(authentication).getId();
        finance.recordConsent(id, request.reference(), me);
        return finance.finance(id, me);
    }

    @GetMapping("/{id}/adjustments")
    @PreAuthorize(OFFICE)
    public List<AdjustmentView> adjustments(@PathVariable Long id, Authentication authentication) {
        UUID me = currentUser.from(authentication).getId();
        return adjustments.list(id).stream().map(a -> view(a, me)).toList();
    }

    @PostMapping("/{id}/adjustments/preview")
    @PreAuthorize(OFFICE)
    @Operation(summary = "Qué cambiaría en el préstamo al devolver dinero (no guarda nada)")
    public AdjustmentService.Effect effect(@PathVariable Long id, @Valid @RequestBody AdjustmentRequest request) {
        return adjustments.preview(id, request.type(), request.paymentId(), request.amount());
    }

    @PostMapping("/{id}/adjustments")
    @PreAuthorize(OFFICE)
    @Operation(summary = "Solicitar una devolución")
    public AdjustmentView request(@PathVariable Long id, @Valid @RequestBody AdjustmentRequest request,
                                  Authentication authentication) {
        UUID me = currentUser.from(authentication).getId();
        return view(adjustments.request(id, request.type(), request.paymentId(), request.amount(), request.reason(),
                me), me);
    }

    @PostMapping("/{id}/adjustments/{adjustmentId}/authorize")
    @PreAuthorize(APPROVERS)
    public AdjustmentView authorize(@PathVariable Long id, @PathVariable Long adjustmentId,
                                    @RequestBody(required = false) AuthorizeRequest request,
                                    Authentication authentication) {
        UUID me = currentUser.from(authentication).getId();
        return view(adjustments.authorize(id, adjustmentId, me,
                request == null ? null : request.cashDeliveredBy()), me);
    }

    @PostMapping("/{id}/adjustments/{adjustmentId}/reject")
    @PreAuthorize(APPROVERS)
    public AdjustmentView reject(@PathVariable Long id, @PathVariable Long adjustmentId,
                                 @Valid @RequestBody NoteRequest request, Authentication authentication) {
        UUID me = currentUser.from(authentication).getId();
        return view(adjustments.reject(id, adjustmentId, me, request.note()), me);
    }

    @PostMapping("/{id}/adjustments/{adjustmentId}/execute")
    @PreAuthorize(OFFICE)
    @Operation(summary = "Aplicar una solicitud autorizada con su comprobante (no mueve dinero)")
    public AdjustmentView execute(@PathVariable Long id, @PathVariable Long adjustmentId,
                                  @Valid @RequestBody ExecutionRequest request, Authentication authentication) {
        UUID me = currentUser.from(authentication).getId();
        return view(adjustments.execute(id, adjustmentId, me, request.reference()), me);
    }

    @GetMapping("/{id}/reconciliation")
    @PreAuthorize(OFFICE)
    @Operation(summary = "Conciliar el préstamo contra su historial y sus pagos")
    public LoanFinanceService.Reconciliation reconciliation(@PathVariable Long id) {
        return finance.reconcile(id);
    }

    private Loan accessible(Long id, Authentication authentication) {
        Loan loan = loans.findDetailById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Préstamo no encontrado"));
        currentUser.requireAccess(authentication, loan);
        return loan;
    }

    private AdjustmentView view(LoanAdjustment a, UUID me) {
        return new AdjustmentView(a.id(), a.type(), a.paymentId(), a.amount(), a.reason(), a.status(),
                a.requestedBy() == null ? "Sistema (aviso de la pasarela)" : name(a.requestedBy()), a.requestedAt(),
                name(a.authorizedBy()), a.authorizedAt(), name(a.executedBy()), a.executedAt(), a.reference(),
                a.closingNote(), me.equals(a.requestedBy()), a.cashDeliveredBy());
    }

    private String name(UUID user) {
        return user == null ? null : users.findById(user).map(User::getFullName).orElse(null);
    }
}
