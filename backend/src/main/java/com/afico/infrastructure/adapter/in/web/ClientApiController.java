package com.afico.infrastructure.adapter.in.web;

import com.afico.domain.exception.ResourceNotFoundException;
import com.afico.infrastructure.adapter.in.web.dto.ClientView;
import com.afico.infrastructure.adapter.in.web.dto.PagedResponse;
import com.afico.infrastructure.adapters.out.persistence.entity.Client;
import com.afico.infrastructure.adapters.out.persistence.repository.ClientRepository;
import com.afico.infrastructure.application.service.PortalAccessService;
import com.afico.infrastructure.security.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

import static com.afico.infrastructure.adapters.out.persistence.repository.LoanSpecifications.clientInPortfolioOf;
import static com.afico.infrastructure.adapters.out.persistence.repository.LoanSpecifications.clientMatches;

/** Consultas de clientes. Un cobrador solo ve a los de su cartera, y sin el código QR que prueba la visita. */
@RestController
@RequestMapping("/api/v1/clients")
@RequiredArgsConstructor
@Transactional(readOnly = true)
@Tag(name = "Clientes", description = "Consultas")
public class ClientApiController {

    private final ClientRepository clients;
    private final PortalAccessService portal;
    private final CurrentUser currentUser;

    @GetMapping
    @Operation(summary = "Listar clientes", description = "search busca por nombre, código o teléfono; total en X-Total-Count")
    public ResponseEntity<List<ClientView>> list(
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size,
            Authentication authentication) {
        UUID scope = currentUser.portfolioScope(authentication);
        Specification<Client> filter = Specification.allOf(clientMatches(search), clientInPortfolioOf(scope));
        return PagedResponse.of(
                clients.findAll(filter, PagedResponse.pageable(page, size, Sort.by("fullName", "id"))),
                scope == null ? ClientView::forOffice : ClientView::forCollector);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Detalle de un cliente")
    public ClientView get(@PathVariable Long id, Authentication authentication) {
        currentUser.requireAccessToClient(authentication, id);
        Client client = clients.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Cliente no encontrado"));
        return currentUser.portfolioScope(authentication) == null
                ? ClientView.forOffice(client) : ClientView.forCollector(client);
    }

    /** El cliente sí recibe su código QR: es lo que muestra al cobrador para probar la visita. */
    @GetMapping("/magic-link/{token}")
    @Operation(summary = "Portal: datos del cliente", description = "El token del enlace es la credencial")
    public PortalClientView byMagicLink(@PathVariable String token) {
        Client client = portal.clientFor(token);
        return new PortalClientView(client.getFullName(), client.getClientCode(), client.getQrToken().toString());
    }

    public record PortalClientView(String fullName, String clientCode, String qrToken) {
    }
}
