package com.afico.infrastructure.adapter.in.web;

import com.afico.application.dto.LoanConditions;
import com.afico.domain.exception.ResourceNotFoundException;
import com.afico.domain.model.FinancialMode;
import com.afico.domain.model.MoratoryTerms;
import com.afico.infrastructure.security.CurrentUser;
import com.afico.infrastructure.service.SimulationDashboardService;
import com.afico.infrastructure.service.SimulationDateService;
import com.afico.infrastructure.service.SimulationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Modo del sistema, dashboard simulado, gastos estimados y comparación de ofertas. */
@RestController
@RequestMapping("/api/v1/simulation")
@RequiredArgsConstructor
@Tag(name = "Simulación")
public class SimulationController {

    private static final String MANAGERS = "hasAnyRole('ADMIN', 'GERENTE')";

    public record Mode(String mode, boolean realOperationsEnabled, List<String> locks, LocalDate realDate,
                       LocalDate businessDate, int maxDaysToFirstPayment) {
    }

    public record DateRequest(@NotNull LocalDate date) {
    }

    public record Expense(Long id, String name, String category, BigDecimal monthlyAmount) {
    }

    public record ExpenseRequest(@NotBlank @Size(max = 120) String name,
                                 @NotNull @Pattern(regexp = "NEGOCIO|TECNICO") String category,
                                 @NotNull @DecimalMin("0.00") BigDecimal monthlyAmount) {
    }

    public record OfferRequest(@NotNull @DecimalMin("1.00") @DecimalMax("10000000.00") BigDecimal principal,
                               @NotNull @DecimalMin("0.00") @DecimalMax("1000.00") BigDecimal interestRate,
                               @NotNull @Pattern(regexp = "DAILY|WEEKLY|BIWEEKLY|MONTHLY") String frequency,
                               @Pattern(regexp = "AMORTIZED|FLAT") String interestMethod,
                               @Min(1) @Max(365) Integer installments, @Min(1) @Max(360) Integer termMonths,
                               LocalDate startDate) {
        @AssertTrue(message = "Indique la fecha del primer pago")
        public boolean isStartDateGivenForFlat() {
            return startDate != null || !"FLAT".equals(interestMethod);
        }
    }

    public record ScenarioRequest(@NotBlank @Size(max = 60) String name,
                                  @NotNull @DecimalMin("0.00") @DecimalMax("100.00") BigDecimal uncollectedPercent,
                                  @NotNull @DecimalMin("0.00") @DecimalMax("10000000.00") BigDecimal operatingCost,
                                  @Min(0) @Max(365) int delayDays) {
    }

    public record MoratoryRequest(@DecimalMin("0") @DecimalMax("999.999999") BigDecimal rate, MoratoryTerms.RatePeriod ratePeriod, Integer dayBasis,
                                  MoratoryTerms.Rounding rounding) {
    }

    public record SimulationRequest(@NotEmpty @Size(max = 4) List<@Valid OfferRequest> offers,
                                    @NotEmpty @Size(max = 4) List<@Valid ScenarioRequest> scenarios,
                                    @Valid MoratoryRequest moratory, Long clientId) {
    }

    private final SimulationDashboardService dashboard;
    private final SimulationService simulator;
    private final JdbcTemplate jdbc;
    private final CurrentUser currentUser;
    private final SimulationDateService clockService;
    private final com.afico.application.dto.FirstPaymentLimit firstPaymentLimit;

    /** Solo lectura: no existe ninguna operación para cambiar el modo. */
    @GetMapping("/mode")
    public Mode mode() {
        var date = clockService.state();
        return new Mode(FinancialMode.CURRENT, false, List.of(
                "La pasarela solo acepta credenciales de prueba (TEST-)",
                "La base rechaza cualquier registro que no sea simulado",
                "No existe ajuste, ruta ni rol que habilite dinero real"), date.realDate(), date.businessDate(),
                firstPaymentLimit.days());
    }

    @GetMapping("/date")
    @PreAuthorize(MANAGERS)
    @Operation(summary = "Fecha de negocio y fecha real")
    public SimulationDateService.State date() {
        return clockService.state();
    }

    @PutMapping("/date")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Adelantar la fecha de negocio (no afecta sesiones ni auditoría)")
    public SimulationDateService.State moveDate(@Valid @RequestBody DateRequest request,
                                                Authentication authentication) {
        return clockService.moveTo(request.date(), currentUser.from(authentication).getId());
    }

    @DeleteMapping("/date")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Regresar a la fecha real; los pagos registrados se conservan")
    public SimulationDateService.State resetDate(Authentication authentication) {
        return clockService.moveTo(null, currentUser.from(authentication).getId());
    }

    @GetMapping("/dashboard")
    @PreAuthorize(MANAGERS)
    @Operation(summary = "Indicadores de la cartera simulada, con su desglose")
    public SimulationDashboardService.Board dashboard(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) UUID collectorId) {
        return dashboard.board(from, to, collectorId);
    }

    @GetMapping("/expenses")
    @PreAuthorize(MANAGERS)
    public List<Expense> expenses() {
        return jdbc.query("SELECT id, name, category, monthly_amount FROM estimated_expenses "
                + "WHERE removed_at IS NULL ORDER BY category, name", (rs, row) -> new Expense(rs.getLong("id"),
                rs.getString("name"), rs.getString("category"), rs.getBigDecimal("monthly_amount")));
    }

    @PostMapping("/expenses")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize(MANAGERS)
    public Map<String, Object> addExpense(@Valid @RequestBody ExpenseRequest request, Authentication authentication) {
        Long id = jdbc.queryForObject("INSERT INTO estimated_expenses (name, category, monthly_amount, created_by) "
                        + "VALUES (?, ?, ?, ?) RETURNING id", Long.class, request.name().trim(), request.category(),
                request.monthlyAmount(), currentUser.from(authentication).getId());
        return Map.of("id", id);
    }

    /** No se borra: queda quién lo quitó y cuándo. */
    @DeleteMapping("/expenses/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize(MANAGERS)
    public void removeExpense(@PathVariable Long id, Authentication authentication) {
        int removed = jdbc.update("UPDATE estimated_expenses SET removed_at = CURRENT_TIMESTAMP, removed_by = ? "
                + "WHERE id = ? AND removed_at IS NULL", currentUser.from(authentication).getId(), id);
        if (removed == 0) {
            throw new ResourceNotFoundException("Gasto no encontrado");
        }
    }

    @PostMapping("/loans")
    @PreAuthorize("hasAnyRole('ADMIN', 'GERENTE', 'OPERADOR')")
    @Operation(summary = "Comparar ofertas y escenarios (no crea préstamos)")
    public SimulationService.Simulation simulate(@Valid @RequestBody SimulationRequest request) {
        MoratoryRequest m = request.moratory();
        MoratoryTerms terms = m == null ? MoratoryTerms.NONE : new MoratoryTerms(null, m.rate(), m.ratePeriod(),
                m.dayBasis(), m.rounding(), clockService.state().businessDate(), "Simulación");
        return simulator.simulate(
                request.offers().stream().map(this::offer).toList(),
                request.scenarios().stream().map(s -> new SimulationService.Scenario(s.name(),
                        s.uncollectedPercent(), s.operatingCost(), s.delayDays())).toList(),
                terms, request.clientId());
    }

    private SimulationService.Offer offer(OfferRequest o) {
        LoanConditions conditions = LoanConditions.of(o.principal(), o.interestRate(), o.frequency(),
                o.interestMethod(), o.installments(), o.termMonths());
        return new SimulationService.Offer(conditions,
                conditions.firstPayment(o.startDate(), clockService.state().businessDate(),
                        firstPaymentLimit.days()));
    }
}
