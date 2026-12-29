package com.afico.infrastructure.adapter.in.web;

import com.afico.domain.exception.ServiceUnavailableException;
import com.afico.domain.model.User;
import com.afico.domain.model.User.UserRole;
import com.afico.domain.model.User.UserStatus;
import com.afico.infrastructure.adapter.in.web.dto.request.CreateUserRequest;
import com.afico.infrastructure.adapter.in.web.dto.response.MessageResponse;
import com.afico.infrastructure.adapter.in.web.dto.response.UserResponse;
import com.afico.infrastructure.service.AccessLinkService;
import com.afico.infrastructure.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/** Cuentas del personal. SecurityConfig limita toda la ruta a ADMIN. */
@RestController
@RequestMapping("/api/v1/users")
@RequiredArgsConstructor
@Tag(name = "Usuarios")
public class UserController {

    private final UserService users;
    private final AccessLinkService links;

    @GetMapping
    @Operation(summary = "Listar usuarios")
    public List<UserResponse> list() {
        return users.findAll().stream().map(UserResponse::of).toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Crear usuario", description = "Sin contraseña, envía por correo un enlace para que la persona cree la suya")
    public UserResponse create(@Valid @RequestBody CreateUserRequest body) {
        User user = users.createUser(body.email(), body.password(), body.fullName(), body.role(), body.phoneNumber());
        return UserResponse.of(user, body.password() == null ? links.sendInvitation(user) : null);
    }

    @PostMapping("/{id}/access-link")
    @Operation(summary = "Enviar enlace de acceso", description = "La persona crea otra contraseña; la actual sirve hasta que lo haga")
    public MessageResponse sendAccessLink(@PathVariable UUID id) {
        if (!links.sendPasswordReset(users.activeUser(id))) {
            throw new ServiceUnavailableException("No se pudo enviar el correo. Revisa la configuración o asigna una contraseña temporal.", null);
        }
        return new MessageResponse("Enlace enviado");
    }

    @PutMapping("/{id}/role")
    @Operation(summary = "Cambiar rol")
    public MessageResponse updateRole(@PathVariable UUID id, @Valid @RequestBody RoleChange body) {
        users.updateRole(id, body.role());
        return new MessageResponse("Rol actualizado");
    }

    @PutMapping("/{id}/status")
    @Operation(summary = "Cambiar estado")
    public MessageResponse updateStatus(@PathVariable UUID id, @Valid @RequestBody StatusChange body) {
        users.updateStatus(id, body.status());
        return new MessageResponse("Estado actualizado");
    }

    @PutMapping("/{id}/password")
    @Operation(summary = "Asignar contraseña temporal", description = "La persona debe cambiarla al entrar")
    public MessageResponse updatePassword(@PathVariable UUID id, @Valid @RequestBody PasswordChange body) {
        users.setTemporaryPassword(id, body.newPassword());
        return new MessageResponse("Contraseña actualizada");
    }

    public record RoleChange(@NotNull(message = "El rol es requerido") UserRole role) {
    }

    public record StatusChange(@NotNull(message = "El estado es requerido") UserStatus status) {
    }

    public record PasswordChange(
            @NotBlank(message = "La contraseña es obligatoria")
            @Size(min = 8, max = 72, message = "La contraseña debe tener de 8 a 72 caracteres")
            String newPassword) {
    }
}
