package com.afico.infrastructure.adapter.in.web;

import com.afico.domain.exception.ResourceNotFoundException;
import com.afico.infrastructure.adapter.in.web.dto.InstallmentView;
import com.afico.infrastructure.adapter.in.web.dto.LoanView;
import com.afico.infrastructure.adapter.in.web.dto.PagedResponse;
import com.afico.infrastructure.adapters.out.persistence.entity.Loan;
import com.afico.infrastructure.adapters.out.persistence.repository.LoanRepository;
import com.afico.infrastructure.adapters.out.persistence.repository.PaymentScheduleRepository;
import com.afico.infrastructure.application.service.CollectionRouteService;
import com.afico.infrastructure.application.service.CollectionRouteService.RouteStop;
import com.afico.infrastructure.application.service.DashboardService;
import com.afico.infrastructure.application.service.DashboardService.Dashboard;
import com.afico.infrastructure.application.service.PortalAccessService;
import com.afico.infrastructure.security.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

import static com.afico.infrastructure.adapters.out.persistence.repository.LoanSpecifications.assignedTo;
import static com.afico.infrastructure.adapters.out.persistence.repository.LoanSpecifications.hasStatus;
import static com.afico.infrastructure.adapters.out.persistence.repository.LoanSpecifications.loanMatches;
import static com.afico.infrastructure.adapters.out.persistence.repository.LoanSpecifications.ofClient;
import static com.afico.infrastructure.adapters.out.persistence.repository.LoanSpecifications.overdueAt;

/** Consultas de la cartera. Un cobrador solo ve los préstamos que tiene asignados. */
@RestController
@RequestMapping("/api/v1/loans")
@RequiredArgsConstructor
@Transactional(readOnly = true)
@Tag(name = "Préstamos", description = "Consultas de la cartera")
public class LoanApiController {

    private final LoanRepository loans;
    private final PaymentScheduleRepository schedules;
    private final DashboardService dashboard;
    private final CollectionRouteService route;
    private final PortalAccessService portal;
    private final CurrentUser currentUser;
    private final Clock clock;

    @GetMapping
    @Operation(summary = "Listar préstamos", description = "Paginado; el total va en X-Total-Count")
    public ResponseEntity<List<LoanView>> list(
            @RequestParam(required = false) Long clientId,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "false") boolean overdue,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size,
            Authentication authentication) {
        LocalDate today = LocalDate.now(clock);
        Specification<Loan> filter = Specification.allOf(
                hasStatus(status == null || status.isBlank() ? null : status.toUpperCase()),
                ofClient(clientId),
                loanMatches(search),
                overdueAt(overdue ? today : null),
                assignedTo(currentUser.portfolioScope(authentication)));
        Sort order = overdue ? Sort.by("nextPaymentDate", "id") : Sort.by(Sort.Direction.DESC, "createdAt", "id");
        return PagedResponse.of(loans.findAll(filter, PagedResponse.pageable(page, size, order)),
                loan -> LoanView.of(loan, today));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Detalle de un préstamo")
    public LoanView get(@PathVariable Long id, Authentication authentication) {
        return LoanView.of(accessible(id, authentication), LocalDate.now(clock));
    }

    @GetMapping("/{id}/schedule")
    @Operation(summary = "Cronograma de cuotas")
    public List<InstallmentView> schedule(@PathVariable Long id, Authentication authentication) {
        accessible(id, authentication);
        LocalDate today = LocalDate.now(clock);
        return schedules.findByLoanIdOrderByPaymentNumberAsc(id).stream()
                .map(installment -> InstallmentView.of(installment, today))
                .toList();
    }

    @GetMapping("/route")
    @Operation(summary = "Ruta de cobro de hoy", description = "Préstamos con cuota vencida o que vence hoy")
    public List<RouteStop> route(Authentication authentication) {
        return route.today(currentUser.portfolioScope(authentication));
    }

    @GetMapping("/dashboard")
    @PreAuthorize("hasAnyRole('ADMIN', 'GERENTE', 'OPERADOR')")
    @Operation(summary = "Indicadores de la cartera")
    public Dashboard dashboard() {
        return dashboard.current();
    }

    @GetMapping("/by-magic-link/{token}")
    @Operation(summary = "Portal: préstamos del cliente", description = "El token del enlace es la credencial")
    public List<LoanView> byMagicLink(@PathVariable String token) {
        LocalDate today = LocalDate.now(clock);
        return loans.findByClientIdOrderByCreatedAtDesc(portal.clientFor(token).getId()).stream()
                .map(loan -> LoanView.of(loan, today))
                .toList();
    }

    private Loan accessible(Long id, Authentication authentication) {
        Loan loan = loans.findDetailById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Préstamo no encontrado"));
        currentUser.requireAccess(authentication, loan);
        return loan;
    }
}
