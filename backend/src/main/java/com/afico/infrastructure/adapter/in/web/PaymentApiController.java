package com.afico.infrastructure.adapter.in.web;

import com.afico.application.port.out.BusinessCalendar;
import com.afico.application.dto.CollectorPayment;
import com.afico.application.dto.PaymentReceipt;
import com.afico.application.port.in.ProcessPaymentUseCase;
import com.afico.domain.exception.ResourceNotFoundException;
import com.afico.domain.model.User;
import com.afico.infrastructure.adapter.in.web.dto.PaymentView;
import com.afico.infrastructure.adapter.out.persistence.entity.Payment;
import com.afico.infrastructure.adapter.out.persistence.repository.LoanRepository;
import com.afico.infrastructure.adapter.out.persistence.repository.PaymentRepository;
import com.afico.infrastructure.service.PortalAccessService;
import com.afico.infrastructure.security.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.UUID;

/** Cobros en campo y consulta de pagos. Las reglas del cobro viven en {@link ProcessPaymentUseCase}. */
@RestController
@RequestMapping("/api/v1/payments")
@RequiredArgsConstructor
@Tag(name = "Pagos", description = "Registro de cobros con evidencia GPS/QR e historial")
public class PaymentApiController {

    private static final int DEFAULT_RANGE_DAYS = 30;
    private static final int MAX_RESULTS = 500;

    private final ProcessPaymentUseCase processPayment;
    private final PaymentRepository payments;
    private final LoanRepository loans;
    private final PortalAccessService portal;
    private final CurrentUser currentUser;
    private final BusinessCalendar calendar;

    @PostMapping
    @Operation(summary = "Registrar un cobro",
            description = "temporaryId hace seguro el reenvío: si ya se registró responde 200 con duplicate=true")
    public ResponseEntity<ReceiptView> register(@Valid @RequestBody PaymentRequest request, Authentication authentication) {
        User user = currentUser.from(authentication);
        PaymentReceipt receipt = processPayment.registerCollectorPayment(new CollectorPayment(
                request.loanId(), request.amount(), request.paymentMethod(), user.getId(),
                user.getRole() == User.UserRole.COBRADOR, request.temporaryId(),
                request.collectorLatitude(), request.collectorLongitude(), request.qrCode(), request.notes()));
        return ResponseEntity.status(receipt.duplicate() ? HttpStatus.OK : HttpStatus.CREATED)
                .body(ReceiptView.of(receipt));
    }

    /** Restringido a personal de oficina en SecurityConfig. */
    @GetMapping
    @Transactional(readOnly = true)
    @Operation(summary = "Listar pagos", description = "Por rango de fechas; por defecto los últimos 30 días")
    public List<PaymentView> list(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "200") int limit) {
        requireSensibleYear(from);
        requireSensibleYear(to);
        LocalDate end = to != null ? to : calendar.today();
        LocalDateTime start = (from != null ? from : end.minusDays(DEFAULT_RANGE_DAYS)).atStartOfDay();
        LocalDateTime until = end.plusDays(1).atStartOfDay();
        PageRequest page = PageRequest.of(0, Math.max(1, Math.min(limit, MAX_RESULTS)));
        List<Payment> found = status == null || status.isBlank()
                ? payments.searchByDateRange(start, until, page)
                : payments.searchByDateRangeAndStatus(start, until, status.toUpperCase(), page);
        return views(found);
    }

    private static void requireSensibleYear(LocalDate date) {
        if (date != null && (date.getYear() < 1900 || date.getYear() > 9999)) {
            throw new IllegalArgumentException("Fecha fuera de rango");
        }
    }

    @GetMapping("/today")
    @Transactional(readOnly = true)
    @Operation(summary = "Cobros de hoy del usuario de la sesión")
    public List<PaymentView> today(Authentication authentication) {
        LocalDate today = calendar.today();
        List<Payment> found = payments.findByCollectorBetween(currentUser.from(authentication).getId(),
                today.atStartOfDay(), today.plusDays(1).atStartOfDay());
        if (found.isEmpty()) {
            return List.of();
        }
        Map<Long, BigDecimal> deducted = payments.cashDeductions(found.stream().map(Payment::getId).toList()).stream()
                .collect(Collectors.toMap(PaymentRepository.Refunded::getPaymentId,
                        PaymentRepository.Refunded::getTotal));
        return views(found).stream()
                .map(v -> v.withCashDeducted(deducted.getOrDefault(v.id(), BigDecimal.ZERO))).toList();
    }

    @GetMapping("/loan/{loanId}")
    @Transactional(readOnly = true)
    @Operation(summary = "Pagos de un préstamo")
    public List<PaymentView> byLoan(@PathVariable Long loanId, Authentication authentication) {
        currentUser.requireAccess(authentication, loans.findDetailById(loanId)
                .orElseThrow(() -> new ResourceNotFoundException("Préstamo no encontrado")));
        return views(payments.findByLoanIdOrderByPaymentDateDesc(loanId));
    }

    @GetMapping("/by-magic-link/{token}")
    @Transactional(readOnly = true)
    @Operation(summary = "Portal: pagos del cliente", description = "El token del enlace es la credencial")
    public List<PaymentView> byMagicLink(@PathVariable String token) {
        return views(payments.findByClientIdOrderByPaymentDateDesc(portal.clientFor(token).getId()));
    }

    private List<PaymentView> views(List<Payment> found) {
        Map<Long, BigDecimal> refunded = found.isEmpty() ? Map.of()
                : payments.refunds(found.stream().map(Payment::getId).toList()).stream()
                        .collect(Collectors.toMap(PaymentRepository.Refunded::getPaymentId,
                                PaymentRepository.Refunded::getTotal));
        return found.stream().map(p -> PaymentView.of(p, refunded.getOrDefault(p.getId(), BigDecimal.ZERO))).toList();
    }

    /** La posición del cliente no se recibe: se toma de la base para que el cobrador no pueda alterarla. */
    public record PaymentRequest(
            @NotNull(message = "El préstamo es obligatorio") Long loanId,
            @NotNull(message = "El monto es obligatorio")
            @Positive(message = "El monto debe ser mayor a cero") BigDecimal amount,
            String paymentMethod,
            @DecimalMin("-90") @DecimalMax("90") Double collectorLatitude,
            @DecimalMin("-180") @DecimalMax("180") Double collectorLongitude,
            @Size(max = 100, message = "El código QR no es válido") String qrCode,
            UUID temporaryId,
            @Size(max = 500, message = "Las notas admiten máximo 500 caracteres") String notes) {
    }

    public record ReceiptView(boolean success, boolean duplicate, Long paymentId, String paymentCode, BigDecimal amount,
                              BigDecimal newBalance, String loanStatus, boolean gpsValidated, boolean qrValidated,
                              Double distanceMeters, LocalDateTime timestamp, String warning) {

        static ReceiptView of(PaymentReceipt receipt) {
            var payment = receipt.payment();
            String warning = payment.getDistanceMeters() != null && !payment.isGpsValidated()
                    ? "El cobro se registró a %.0f m del domicilio del cliente".formatted(payment.getDistanceMeters())
                    : null;
            return new ReceiptView(true, receipt.duplicate(), payment.getId(), payment.getPaymentCode(),
                    payment.getAmount(), receipt.loan().getOutstandingBalance(), receipt.loan().getStatus(),
                    payment.isGpsValidated(), payment.isQrValidated(), payment.getDistanceMeters(),
                    payment.getPaymentDate(), warning);
        }
    }
}
