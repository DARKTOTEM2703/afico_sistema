package com.afico.infrastructure.adapter.out.persistence;

import com.afico.infrastructure.security.TokenHash;
import com.afico.application.port.out.LoadClientPort;
import com.afico.domain.model.Client;
import com.afico.infrastructure.adapter.out.persistence.repository.ClientRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class ClientPersistenceAdapter implements LoadClientPort {

    private final ClientRepository repository;

    @Override
    public Optional<Client> loadClientById(Long id) {
        return repository.findById(id).map(this::toDomain);
    }

    /** Un enlace vencido se comporta igual que uno inexistente. */
    @Override
    public Optional<Client> loadClientByMagicLinkToken(UUID token) {
        return repository.findByMagicLinkToken(TokenHash.of(token.toString()))
                .filter(c -> c.getMagicLinkExpiresAt() == null || c.getMagicLinkExpiresAt().isAfter(LocalDateTime.now()))
                .map(this::toDomain);
    }

    @Override
    public Optional<Client> loadClientByPhone(String phone) {
        return repository.findByPhone(phone).map(this::toDomain);
    }

    private Client toDomain(com.afico.infrastructure.adapter.out.persistence.entity.Client e) {
        Client c = new Client();
        c.setId(e.getId());
        c.setFullName(e.getFullName());
        c.setEmail(e.getEmail());
        c.setPhoneNumber(e.getPhone());
        c.setAddress(e.getAddress());
        c.setStatus(e.getStatus());
        c.setLatitude(e.getLatitude() != null ? e.getLatitude().doubleValue() : null);
        c.setLongitude(e.getLongitude() != null ? e.getLongitude().doubleValue() : null);
        c.setQrToken(e.getQrToken());
        return c;
    }
}
