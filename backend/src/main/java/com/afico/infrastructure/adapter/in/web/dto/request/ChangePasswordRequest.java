package com.afico.infrastructure.adapter.in.web.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Con el enlace del correo. */
public record ChangePasswordRequest(
        @NotBlank(message = "El token es requerido") String token,
        @NotBlank(message = "La nueva contraseña es requerida")
        @Size(min = 8, max = 72, message = "La contraseña debe tener de 8 a 72 caracteres")
        String newPassword) {
}
