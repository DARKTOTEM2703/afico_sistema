package com.afico.infrastructure.adapter.in.web.dto;

import com.afico.infrastructure.adapters.out.persistence.entity.Client;
import com.fasterxml.jackson.annotation.JsonInclude;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** qrToken y el estado del portal solo se incluyen para el personal de oficina: un cobrador podría simular visitas. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ClientView(
        String id,
        String clientCode,
        String fullName,
        String phone,
        String email,
        String address,
        String city,
        String state,
        BigDecimal latitude,
        BigDecimal longitude,
        String identificationNumber,
        String notes,
        String status,
        LocalDateTime createdAt,
        String qrToken,
        LocalDateTime portalLinkExpiresAt) {

    public static ClientView forOffice(Client c) {
        return of(c, c.getQrToken().toString(), c.getMagicLinkToken() == null ? null : c.getMagicLinkExpiresAt());
    }

    public static ClientView forCollector(Client c) {
        return of(c, null, null);
    }

    private static ClientView of(Client c, String qrToken, LocalDateTime portalLinkExpiresAt) {
        return new ClientView(String.valueOf(c.getId()), c.getClientCode(), c.getFullName(), c.getPhone(), c.getEmail(),
                c.getAddress(), c.getCity(), c.getState(), c.getLatitude(), c.getLongitude(),
                c.getIdentificationNumber(), c.getNotes(), c.getStatus(), c.getCreatedAt(), qrToken, portalLinkExpiresAt);
    }
}
