package com.afico.infrastructure.adapter.in.web.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ChangeOwnPasswordRequest(
        @NotBlank(message = "La contraseña actual es requerida") String currentPassword,
        @NotBlank(message = "La nueva contraseña es requerida")
        @Size(min = 8, max = 72, message = "La contraseña debe tener de 8 a 72 caracteres")
        String newPassword) {
}
