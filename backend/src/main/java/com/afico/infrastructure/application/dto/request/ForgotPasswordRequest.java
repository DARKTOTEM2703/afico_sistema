package com.afico.infrastructure.application.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ForgotPasswordRequest(
        @NotBlank(message = "El correo es requerido")
        @Email(message = "Correo inválido")
        @Size(max = 255, message = "Correo inválido")
        String email) {
}
