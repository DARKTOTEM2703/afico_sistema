package com.afico.infrastructure.adapter.in.web.dto.request;

import com.afico.domain.model.User.UserRole;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Sin contraseña, la persona recibe un enlace por correo para crear la suya. */
public record CreateUserRequest(
        @NotBlank(message = "El correo es requerido") @Email(message = "Correo inválido") String email,
        @NotBlank(message = "El nombre es requerido")
        @Size(max = 100, message = "El nombre admite máximo 100 caracteres") String fullName,
        @NotNull(message = "El rol es requerido") UserRole role,
        @Size(max = 20, message = "El teléfono admite máximo 20 caracteres") String phoneNumber,
        @Size(min = 8, max = 72, message = "La contraseña debe tener de 8 a 72 caracteres")
        String password) {
}
