package com.afico.infrastructure.application.service;

import com.afico.domain.exception.ResourceNotFoundException;
import com.afico.infrastructure.adapters.out.persistence.entity.Client;
import com.afico.infrastructure.adapters.out.persistence.repository.ClientRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.UUID;

/** Enlace personal con el que un cliente consulta sus préstamos. Quien tiene el enlace tiene el acceso, por eso caduca. */
@Service
@RequiredArgsConstructor
public class PortalAccessService {

    private final ClientRepository clients;
    private final Clock clock;

    @Value("${app.portal.link-days:90}")
    private int linkDays;

    @Value("${app.frontend.url}")
    private String frontendUrl;

    /** Un token mal formado, desconocido o vencido recibe la misma respuesta. */
    @Transactional(readOnly = true)
    public Client clientFor(String token) {
        return parse(token)
                .flatMap(clients::findByMagicLinkToken)
                .filter(c -> c.getMagicLinkExpiresAt() == null
                        || c.getMagicLinkExpiresAt().isAfter(LocalDateTime.now(clock)))
                .orElseThrow(() -> new ResourceNotFoundException("El enlace no es válido o ya venció"));
    }

    /** Genera un enlace nuevo; el anterior deja de funcionar. */
    @Transactional
    public PortalLink issue(Long clientId) {
        Client client = find(clientId);
        client.setMagicLinkToken(UUID.randomUUID());
        client.setMagicLinkExpiresAt(LocalDateTime.now(clock).plusDays(linkDays));
        return new PortalLink(frontendUrl + "/portal?token=" + client.getMagicLinkToken(), client.getMagicLinkExpiresAt());
    }

    @Transactional
    public void revoke(Long clientId) {
        Client client = find(clientId);
        client.setMagicLinkToken(null);
        client.setMagicLinkExpiresAt(null);
    }

    private Client find(Long clientId) {
        return clients.findById(clientId).orElseThrow(() -> new ResourceNotFoundException("Cliente no encontrado"));
    }

    private static java.util.Optional<UUID> parse(String token) {
        try {
            return java.util.Optional.of(UUID.fromString(token));
        } catch (IllegalArgumentException e) {
            return java.util.Optional.empty();
        }
    }

    public record PortalLink(String url, LocalDateTime expiresAt) {
    }
}
