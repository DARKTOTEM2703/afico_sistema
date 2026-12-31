package com.afico.infrastructure.service;

import com.afico.domain.exception.BusinessRuleException;
import com.afico.domain.exception.ConflictException;
import com.afico.domain.exception.ResourceNotFoundException;
import com.afico.domain.model.User;
import com.afico.domain.model.User.UserRole;
import com.afico.domain.model.User.UserStatus;
import com.afico.infrastructure.adapter.out.persistence.repository.UserRepository;
import com.afico.infrastructure.security.RefreshTokenService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

/** Cuentas del personal. Cambiar rol, estado o contraseña cierra las sesiones abiertas de esa persona. */
@Service
@Transactional
@RequiredArgsConstructor
public class UserService {

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final RefreshTokenService refreshTokens;

    /** @param password temporal, o null si la persona creará la suya desde el enlace del correo */
    public User createUser(String email, String password, String fullName, UserRole role, String phoneNumber) {
        String address = email.trim().toLowerCase(Locale.ROOT);
        if (users.existsByEmailIgnoreCase(address)) {
            throw new ConflictException("Ya existe un usuario con ese correo");
        }
        String initial = password == null ? UUID.randomUUID().toString() : password; // sin contraseña: nadie la conoce
        User user = new User(address, passwordEncoder.encode(initial), fullName, role);
        user.setPhoneNumber(phoneNumber);
        user.setRequiresPasswordChange(true);
        return users.save(user);
    }

    @Transactional(readOnly = true)
    public List<User> findAll() {
        return users.findAll();
    }

    @Transactional(readOnly = true)
    public User activeUser(UUID id) {
        User user = user(id);
        if (user.getStatus() != UserStatus.ACTIVE || user.getRole() == UserRole.CLIENT) {
            throw new BusinessRuleException("La cuenta debe estar activa y ser del personal");
        }
        return user;
    }

    public void setTemporaryPassword(UUID id, String password) {
        User user = user(id);
        user.setPassword(passwordEncoder.encode(password));
        user.setRequiresPasswordChange(true);
        saveAndCloseSessions(user);
    }

    public void updateStatus(UUID id, UserStatus status) {
        User user = user(id);
        user.setStatus(status);
        saveAndCloseSessions(user);
    }

    public void updateRole(UUID id, UserRole role) {
        User user = user(id);
        user.setRole(role);
        saveAndCloseSessions(user);
    }

    private void saveAndCloseSessions(User user) {
        users.save(user);
        refreshTokens.revokeAllUserTokens(user);
    }

    private User user(UUID id) {
        return users.findById(id).orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado"));
    }
}
