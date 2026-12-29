package com.afico.infrastructure.adapter.in.web.dto.response;

import com.afico.domain.model.User;

import java.time.LocalDateTime;

/** @param invitationSent si salió el correo con el enlace de acceso; null cuando no se pidió enviarlo */
public record UserResponse(String id, String email, String fullName, String phoneNumber, String role, String status,
                           LocalDateTime createdAt, LocalDateTime lastLogin, Boolean invitationSent) {

    public static UserResponse of(User user) {
        return of(user, null);
    }

    public static UserResponse of(User user, Boolean invitationSent) {
        return new UserResponse(user.getId().toString(), user.getEmail(), user.getFullName(), user.getPhoneNumber(),
                user.getRole().name(), user.getStatus().name(), user.getCreatedAt(), user.getLastLogin(), invitationSent);
    }
}
