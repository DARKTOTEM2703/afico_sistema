package com.afico.infrastructure.adapter.in.web;

import com.afico.application.dto.response.ClientResponse;
import com.afico.application.port.out.LoadClientPort;
import com.afico.domain.model.Client;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

/**
 * ClientController - REST endpoints for client operations
 * Used by: Admin, Cobrador (collector route), Cliente (magic link portal)
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/clients")
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@Tag(name = "Clientes", description = "Endpoints para gestión de clientes")
public class ClientController {

    private final LoadClientPort loadClientPort;

    @GetMapping("/{clientId}")
    @Operation(summary = "Obtener cliente por ID")
    public ResponseEntity<ClientResponse> getClient(@PathVariable String clientId) {
        try {
            UUID id = UUID.fromString(clientId);
            return loadClientPort.loadClientById(id)
                    .map(this::toResponse)
                    .map(ResponseEntity::ok)
                    .orElse(ResponseEntity.notFound().build());
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().build();
        }
    }

    /**
     * Magic Link - Client portal access by token (RF-07)
     * URL: /api/v1/clients/magic-link/{token}
     */
    @GetMapping("/magic-link/{token}")
    @Operation(summary = "Acceso por Magic Link - Cliente ve sus préstamos")
    public ResponseEntity<ClientResponse> getClientByMagicLink(@PathVariable String token) {
        try {
            UUID tokenUuid = UUID.fromString(token);
            return loadClientPort.loadClientByMagicLinkToken(tokenUuid)
                    .map(this::toResponse)
                    .map(ResponseEntity::ok)
                    .orElse(ResponseEntity.notFound().build());
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().build();
        }
    }

    @GetMapping("/phone/{phone}")
    @Operation(summary = "Obtener cliente por teléfono")
    public ResponseEntity<ClientResponse> getClientByPhone(@PathVariable String phone) {
        return loadClientPort.loadClientByPhone(phone)
                .map(this::toResponse)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    private ClientResponse toResponse(Client c) {
        ClientResponse r = new ClientResponse();
        r.setId(c.getId() != null ? c.getId().toString() : null);
        r.setFullName(c.getFullName());
        r.setPhone(c.getPhoneNumber());
        r.setAddress(c.getAddress());
        r.setStatus("ACTIVE");
        return r;
    }
}
