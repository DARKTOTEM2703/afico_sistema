package com.afico.domain.service;

import com.afico.domain.model.User;
import com.afico.domain.model.User.UserRole;
import com.afico.domain.model.User.UserStatus;
import com.afico.infrastructure.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * User Service - Lógica de negocio para usuarios
 */
@Service
@Transactional
public class UserService {
    
    @Autowired
    private UserRepository userRepository;
    
    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private com.afico.infrastructure.application.service.RefreshTokenService refreshTokens;
    
    /**
     * Crear nuevo usuario con contraseña hasheada
     */
    public User createUser(String email, String password, String fullName, UserRole role, String phoneNumber) {
        if (userRepository.existsByEmail(email)) {
            throw new com.afico.domain.exception.ConflictException("Ya existe un usuario con ese correo");
        }
        
        String hashedPassword = passwordEncoder.encode(password);
        User user = new User(email, hashedPassword, fullName, role);
        user.setPhoneNumber(phoneNumber);
        user.setRequiresPasswordChange(true); // la contraseña la conoce quien lo dio de alta
        
        return userRepository.save(user);
    }
    
    /**
     * Autenticar usuario con email y contraseña
     */
    public Optional<User> authenticate(String email, String password) {
        Optional<User> userOpt = userRepository.findByEmail(email);
        
        if (userOpt.isPresent()) {
            User user = userOpt.get();
            if (passwordEncoder.matches(password, user.getPassword()) && 
                user.getStatus() == UserStatus.ACTIVE) {
                // Actualizar último login
                user.setLastLogin(LocalDateTime.now());
                userRepository.save(user);
                return Optional.of(user);
            }
        }
        
        return Optional.empty();
    }
    
    /**
     * Obtener usuario por email
     */
    public Optional<User> findByEmail(String email) {
        return userRepository.findByEmail(email);
    }
    
    /**
     * Obtener usuario por ID
     */
    public Optional<User> findById(UUID id) {
        return userRepository.findById(id);
    }
    
    /**
     * Listar todos los usuarios
     */
    public List<User> findAll() {
        return userRepository.findAll();
    }
    
    /**
     * Listar usuarios por rol
     */
    public List<User> findByRole(UserRole role) {
        return userRepository.findByRole(role);
    }
    
    /**
     * Listar usuarios activos por rol
     */
    public List<User> findActiveUsersByRole(UserRole role) {
        return userRepository.findByRoleAndStatus(role, UserStatus.ACTIVE);
    }
    
    /**
     * Cambiar contraseña
     */
    public void changePassword(UUID userId, String newPassword) {
        User user = userRepository.findById(userId)
            .orElseThrow(() -> new IllegalArgumentException("User not found"));
        
        String hashedPassword = passwordEncoder.encode(newPassword);
        user.setPassword(hashedPassword);
        user.setRequiresPasswordChange(true);
        userRepository.save(user);
        refreshTokens.revokeAllUserTokens(user);
    }
    
    /**
     * Actualizar estado del usuario
     */
    public void updateStatus(UUID userId, UserStatus status) {
        User user = userRepository.findById(userId)
            .orElseThrow(() -> new IllegalArgumentException("User not found"));
        
        user.setStatus(status);
        userRepository.save(user);
        refreshTokens.revokeAllUserTokens(user);
    }
    
    /**
     * Actualizar rol del usuario
     */
    public void updateRole(UUID userId, UserRole role) {
        User user = userRepository.findById(userId)
            .orElseThrow(() -> new IllegalArgumentException("User not found"));
        
        user.setRole(role);
        userRepository.save(user);
        refreshTokens.revokeAllUserTokens(user);
    }
    
    /**
     * Contar usuarios activos por rol
     */
    public long countActiveUsersByRole(UserRole role) {
        return userRepository.countActiveUsersByRole(role);
    }
}
