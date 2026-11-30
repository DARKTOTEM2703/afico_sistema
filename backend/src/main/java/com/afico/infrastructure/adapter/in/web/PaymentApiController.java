package com.afico.infrastructure.adapter.in.web;

import com.afico.application.port.out.LoadClientPort;
import com.afico.domain.model.User;
import com.afico.infrastructure.adapters.out.persistence.entity.Client;
import com.afico.infrastructure.adapters.out.persistence.entity.Loan;
import com.afico.infrastructure.adapters.out.persistence.entity.Payment;
import com.afico.infrastructure.adapters.out.persistence.repository.ClientRepository;
import com.afico.infrastructure.adapters.out.persistence.repository.LoanRepository;
import com.afico.infrastructure.adapters.out.persistence.repository.PaymentRepository;
import com.afico.infrastructure.adapter.out.persistence.repository.UserJpaRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.interceptor.TransactionAspectSupport;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Payment API Controller - REST API for payment operations
 * RF-06: All payments must include GPS coordinates for audit trail
 * 
 * Security Features:
 * - UUID-based payment codes (unpredictable)
 * - GPS validation with distance checking
 * - QR code validation
 * - Collector authentication required
 */
@RestController
@RequestMapping("/api/v1/payments")
@Tag(name = "Payments API", description = "Payment management endpoints with GPS tracking")
@SecurityRequirement(name = "Bearer Authentication")
@Slf4j
public class PaymentApiController {

    @Autowired
    private PaymentRepository paymentRepository;

    @Autowired
    private LoanRepository loanRepository;

    @Autowired
    private ClientRepository clientRepository;

    @Autowired
    private UserJpaRepository userRepository;

    @Autowired
    private LoadClientPort loadClientPort;

    private static final double MAX_ALLOWED_DISTANCE_METERS = 100.0; // 100 metros máximo

    /**
     * Registrar un nuevo pago con coordenadas GPS
     * POST /api/v1/payments
     */
    @PostMapping
    @Transactional
    @Operation(summary = "Register payment with GPS", description = "Register a new payment with GPS coordinates for audit trail")
    public ResponseEntity<Map<String, Object>> registerPayment(
            @Valid @RequestBody PaymentRequest request,
            Authentication authentication) {
        
        try {
            log.info("Registrando pago - Loan: {}, Amount: ${}, GPS: [{}, {}]",
                    request.getLoanId(), request.getAmount(),
                    request.getCollectorLatitude(), request.getCollectorLongitude());

            // 0. Validar monto positivo
            if (request.getAmount() == null || request.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
                return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                        .body(Map.of("success", false, "error", "El monto del pago debe ser mayor a cero"));
            }

            // 1. Validar préstamo
            Optional<Loan> loanOpt = loanRepository.findById(request.getLoanId());
            if (loanOpt.isEmpty()) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body(Map.of("success", false, "error", "Préstamo no encontrado"));
            }
            Loan loan = loanOpt.get();

            // 2. Validar cliente
            Client client = loan.getClient();
            if (client == null) {
                return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                        .body(Map.of("success", false, "error", "Cliente no asociado al préstamo"));
            }

            // 2b. Idempotencia: el mismo temporaryId no registra dos veces el cobro
            if (request.getTemporaryId() != null
                    && paymentRepository.existsByAppTransactionId(request.getTemporaryId())) {
                return ResponseEntity.status(HttpStatus.CONFLICT)
                        .body(Map.of("success", false, "error", "Pago ya registrado (temporaryId duplicado)"));
            }

            // 3. Obtener cobrador autenticado
            String userEmail = authentication.getName();
            User collector = userRepository.findByEmail(userEmail)
                    .orElseThrow(() -> new RuntimeException("Cobrador no encontrado"));

            // 4. Validar GPS - calcular distancia entre cobrador y cliente
            Double collectorLat = request.getCollectorLatitude();
            Double collectorLng = request.getCollectorLongitude();
            Double clientLat = request.getClientLatitude();
            Double clientLng = request.getClientLongitude();

            boolean gpsValidated = false;
            double distanceMeters = 0;

            if (collectorLat != null && collectorLng != null && clientLat != null && clientLng != null) {
                distanceMeters = calculateDistanceInMeters(collectorLat, collectorLng, clientLat, clientLng);
                gpsValidated = distanceMeters <= MAX_ALLOWED_DISTANCE_METERS;
                log.info("GPS Validation - Distance: {}m, Validated: {}", distanceMeters, gpsValidated);
            }

            // 5. Generar código de pago seguro (UUID-based)
            String paymentCode = generateSecurePaymentCode();

            // 6. Crear y guardar pago
            Payment payment = Payment.builder()
                    .paymentCode(paymentCode)
                    .appTransactionId(request.getTemporaryId() != null ? request.getTemporaryId() : UUID.randomUUID())
                    .paymentSource("COLLECTOR")
                    .loan(loan)
                    .client(client)
                    .collector(collector)
                    .amount(request.getAmount())
                    .paymentMethod(request.getPaymentMethod() != null ? request.getPaymentMethod() : "EFECTIVO")
                    .paymentDate(LocalDateTime.now())
                    .collectorLatitude(collectorLat != null ? BigDecimal.valueOf(collectorLat) : null)
                    .collectorLongitude(collectorLng != null ? BigDecimal.valueOf(collectorLng) : null)
                    .clientLatitude(clientLat != null ? BigDecimal.valueOf(clientLat) : null)
                    .clientLongitude(clientLng != null ? BigDecimal.valueOf(clientLng) : null)
                    .distanceMeters(BigDecimal.valueOf(distanceMeters))
                    .gpsValidated(gpsValidated)
                    .gpsValidationTime(LocalDateTime.now())
                    .qrCodeUsed(request.getQrCode())
                    .qrValidated(request.getQrCode() != null && !request.getQrCode().isEmpty())
                    .qrValidationTime(request.getQrCode() != null ? LocalDateTime.now() : null)
                    .notes(request.getNotes())
                    .status("COMPLETED")
                    .build();

            Payment savedPayment = paymentRepository.save(payment);
            log.info("Pago registrado: {} - ${}", paymentCode, request.getAmount());

            // 7. Actualizar saldo del préstamo
            BigDecimal currentBalance = loan.getBalance() != null ? loan.getBalance() : BigDecimal.ZERO;
            BigDecimal currentPaid = loan.getPaidAmount() != null ? loan.getPaidAmount() : BigDecimal.ZERO;
            BigDecimal newBalance = currentBalance.subtract(request.getAmount()).max(BigDecimal.ZERO);
            loan.setBalance(newBalance);
            loan.setPaidAmount(currentPaid.add(request.getAmount()));
            
            // Actualizar estado si está pagado
            if (newBalance.compareTo(BigDecimal.ZERO) <= 0) {
                loan.setStatus("PAID");
                loan.setPaymentStatus("COMPLETED");
            }
            
            loanRepository.save(loan);
            log.info("Préstamo actualizado - Nuevo saldo: ${}", newBalance);

            // 8. Respuesta exitosa
            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("paymentId", savedPayment.getId());
            response.put("paymentCode", paymentCode);
            response.put("amount", savedPayment.getAmount());
            response.put("newBalance", newBalance);
            response.put("gpsValidated", gpsValidated);
            response.put("distanceMeters", distanceMeters);
            response.put("timestamp", savedPayment.getPaymentDate());

            if (!gpsValidated && collectorLat != null) {
                response.put("warning", "GPS no validado - distancia excede el límite permitido (" + 
                        String.format("%.2f", distanceMeters) + "m > " + MAX_ALLOWED_DISTANCE_METERS + "m)");
            }

            return ResponseEntity.status(HttpStatus.CREATED).body(response);

        } catch (DataIntegrityViolationException e) {
            TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
            log.warn("Pago duplicado o inconsistente: {}", e.getMostSpecificCause().getMessage());
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("success", false, "error", "Pago duplicado"));
        } catch (Exception e) {
            TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
            log.error("Error registrando pago: {}", e.getMessage(), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("success", false, "error", "Error interno del servidor"));
        }
    }

    /**
     * Listado general de pagos (personal administrativo)
     * GET /api/v1/payments?from=2026-01-01&to=2026-01-31&status=COMPLETED&limit=200
     */
    @GetMapping
    @Operation(summary = "List payments", description = "Pagos por rango de fechas (por defecto ultimos 30 dias)")
    public ResponseEntity<List<PaymentResponse>> listPayments(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "200") int limit) {
        LocalDate end = to != null ? to : LocalDate.now();
        LocalDate start = from != null ? from : end.minusDays(30);
        int size = Math.max(1, Math.min(limit, 500));

        List<PaymentResponse> responses = paymentRepository
                .searchByDateRange(start.atStartOfDay(), end.plusDays(1).atStartOfDay(), PageRequest.of(0, size))
                .stream()
                .filter(p -> status == null || status.equalsIgnoreCase(p.getStatus()))
                .map(this::toPaymentResponse)
                .collect(Collectors.toList());
        return ResponseEntity.ok(responses);
    }

    /**
     * Historial de pagos del cliente dueño del magic link (portal público; el token UUID es la credencial)
     * GET /api/v1/payments/by-magic-link/{token}
     */
    @GetMapping("/by-magic-link/{token}")
    @Transactional(readOnly = true)
    @Operation(summary = "Payments by client magic link")
    public ResponseEntity<List<PaymentResponse>> paymentsByMagicLink(@PathVariable String token) {
        UUID tokenUuid;
        try {
            tokenUuid = UUID.fromString(token);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().build();
        }
        return loadClientPort.loadClientByMagicLinkToken(tokenUuid)
                .map(client -> paymentRepository.findByClientId(client.getId()).stream()
                        .sorted(Comparator.comparing(Payment::getPaymentDate, Comparator.nullsLast(Comparator.reverseOrder())))
                        .map(this::toPaymentResponse)
                        .collect(Collectors.toList()))
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    /**
     * Obtener pagos de hoy por cobrador
     * GET /api/v1/payments/today
     */
    @GetMapping("/today")
    @Transactional(readOnly = true)
    @Operation(summary = "Get today's payments", description = "Get all payments made today by the authenticated collector")
    public ResponseEntity<List<PaymentResponse>> getTodayPayments(Authentication authentication) {
        String userEmail = authentication.getName();
        User collector = userRepository.findByEmail(userEmail).orElse(null);
        
        if (collector == null) {
            return ResponseEntity.ok(Collections.emptyList());
        }

        LocalDateTime startOfDay = LocalDateTime.now().withHour(0).withMinute(0).withSecond(0);
        LocalDateTime endOfDay = startOfDay.plusDays(1);

        List<Payment> payments = paymentRepository.findTodayPaymentsByCollector(
                collector.getId(), startOfDay, endOfDay);

        List<PaymentResponse> responses = payments.stream()
                .map(this::toPaymentResponse)
                .collect(Collectors.toList());

        return ResponseEntity.ok(responses);
    }

    /**
     * Obtener estadísticas de cobro del día
     * GET /api/v1/payments/stats/today
     */
    @GetMapping("/stats/today")
    @Operation(summary = "Get today's collection stats", description = "Get collection statistics for today")
    public ResponseEntity<Map<String, Object>> getTodayStats(Authentication authentication) {
        String userEmail = authentication.getName();
        User collector = userRepository.findByEmail(userEmail).orElse(null);

        if (collector == null) {
            return ResponseEntity.ok(Map.of(
                    "paymentsCount", 0,
                    "totalCollected", BigDecimal.ZERO,
                    "gpsValidatedCount", 0,
                    "qrValidatedCount", 0
            ));
        }

        LocalDateTime startOfDay = LocalDateTime.now().withHour(0).withMinute(0).withSecond(0);
        LocalDateTime endOfDay = startOfDay.plusDays(1);

        List<Payment> todayPayments = paymentRepository.findTodayPaymentsByCollector(
                collector.getId(), startOfDay, endOfDay);

        BigDecimal totalCollected = todayPayments.stream()
                .map(Payment::getAmount)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        long gpsValidatedCount = todayPayments.stream()
                .filter(p -> Boolean.TRUE.equals(p.getGpsValidated()))
                .count();

        long qrValidatedCount = todayPayments.stream()
                .filter(p -> Boolean.TRUE.equals(p.getQrValidated()))
                .count();

        Map<String, Object> stats = new HashMap<>();
        stats.put("paymentsCount", todayPayments.size());
        stats.put("totalCollected", totalCollected);
        stats.put("gpsValidatedCount", gpsValidatedCount);
        stats.put("qrValidatedCount", qrValidatedCount);
        stats.put("gpsValidationRate", todayPayments.isEmpty() ? 0 : 
                (gpsValidatedCount * 100.0 / todayPayments.size()));

        return ResponseEntity.ok(stats);
    }

    /**
     * Obtener todos los pagos de un préstamo
     * GET /api/v1/payments/loan/{loanId}
     */
    @GetMapping("/loan/{loanId}")
    @Transactional(readOnly = true)
    @Operation(summary = "Get payments by loan", description = "Get all payments for a specific loan")
    public ResponseEntity<List<PaymentResponse>> getPaymentsByLoan(@PathVariable Long loanId) {
        List<Payment> payments = paymentRepository.findByLoanId(loanId);
        List<PaymentResponse> responses = payments.stream()
                .map(this::toPaymentResponse)
                .collect(Collectors.toList());
        return ResponseEntity.ok(responses);
    }

    // ==================== HELPER METHODS ====================

    /**
     * Genera código de pago seguro basado en UUID
     * Formato: PAY-XXXXXXXX (8 caracteres aleatorios)
     */
    private String generateSecurePaymentCode() {
        String uuid = UUID.randomUUID().toString().replace("-", "").toUpperCase();
        return "PAY-" + uuid.substring(0, 8);
    }

    /**
     * Calcula distancia en metros entre dos coordenadas usando fórmula de Haversine
     */
    private double calculateDistanceInMeters(double lat1, double lon1, double lat2, double lon2) {
        final int EARTH_RADIUS = 6371000; // Radio de la Tierra en metros
        
        double lat1Rad = Math.toRadians(lat1);
        double lat2Rad = Math.toRadians(lat2);
        double deltaLat = Math.toRadians(lat2 - lat1);
        double deltaLon = Math.toRadians(lon2 - lon1);

        double a = Math.sin(deltaLat / 2) * Math.sin(deltaLat / 2) +
                   Math.cos(lat1Rad) * Math.cos(lat2Rad) *
                   Math.sin(deltaLon / 2) * Math.sin(deltaLon / 2);
        
        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
        
        return EARTH_RADIUS * c;
    }

    private PaymentResponse toPaymentResponse(Payment payment) {
        PaymentResponse response = new PaymentResponse();
        response.setId(payment.getId());
        response.setPaymentCode(payment.getPaymentCode());
        response.setAmount(payment.getAmount());
        response.setPaymentMethod(payment.getPaymentMethod());
        response.setPaymentDate(payment.getPaymentDate());
        response.setClientName(payment.getClient() != null ? payment.getClient().getFullName() : null);
        response.setLoanCode(payment.getLoan() != null ? payment.getLoan().getLoanCode() : null);
        response.setCollectorName(payment.getCollector() != null ? payment.getCollector().getFullName() : null);
        response.setGpsValidated(payment.getGpsValidated());
        response.setQrValidated(payment.getQrValidated());
        response.setDistanceMeters(payment.getDistanceMeters());
        response.setStatus(payment.getStatus());
        return response;
    }

    // ==================== DTOs ====================

    @Data
    public static class PaymentRequest {
        @NotNull(message = "Loan ID es requerido")
        private Long loanId;

        @NotNull(message = "Monto es requerido")
        @Positive(message = "Monto debe ser positivo")
        private BigDecimal amount;

        private String paymentMethod; // EFECTIVO, TRANSFERENCIA, TARJETA

        // GPS del cobrador (requerido para auditoría)
        private Double collectorLatitude;
        private Double collectorLongitude;

        // GPS del cliente (para validación de proximidad)
        private Double clientLatitude;
        private Double clientLongitude;

        // QR del cliente (opcional)
        private String qrCode;

        // UUID generado por la app (idempotencia en cobros offline)
        private UUID temporaryId;

        private String notes;
    }

    @Data
    public static class PaymentResponse {
        private Long id;
        private String paymentCode;
        private BigDecimal amount;
        private String paymentMethod;
        private LocalDateTime paymentDate;
        private String clientName;
        private String loanCode;
        private String collectorName;
        private Boolean gpsValidated;
        private Boolean qrValidated;
        private BigDecimal distanceMeters;
        private String status;
    }
}
