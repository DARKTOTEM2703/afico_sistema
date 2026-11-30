package com.afico.domain.model;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * User Entity - Representa usuarios del sistema con roles
 */
@Entity
@Table(name = "users")
@JsonIgnoreProperties(ignoreUnknown = true)
public class User {
    
    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    @Column(name = "user_id")
    private UUID id;
    
    @Column(nullable = false, unique = true)
    private String email;
    
    @Column(nullable = false)
    private String password; // BCrypt hashed
    
    @Column(name = "full_name", nullable = false)
    private String fullName;
    
    @Column(name = "phone_number")
    private String phoneNumber;
    
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private UserRole role;
    
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private UserStatus status;
    
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
    
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
    
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    @Column(name = "last_login")
    private LocalDateTime lastLogin;
    
    // Magic Link para autenticación y recuperación de contraseña
    @Column(name = "magic_link_token", unique = true, length = 36)
    private String magicLinkToken;
    
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    @Column(name = "magic_link_expires_at")
    private LocalDateTime magicLinkExpiresAt;

    
    // Flag para obligar cambio de contraseña en primer login
    @Column(name = "requires_password_change")
    private Boolean requiresPasswordChange = false;
    
    // Zona de trabajo (para cobradores)
    @Column(name = "zone")
    private String zone;
    
    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
        if (status == null) {
            status = UserStatus.ACTIVE;
        }
        if (requiresPasswordChange == null) {
            requiresPasswordChange = false;
        }
    }
    
    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
    
    // Enum para roles
    public enum UserRole {
        ADMIN,      // Acceso completo al sistema
        GERENTE,    // Gestión de préstamos y usuarios
        COBRADOR,   // Ver y gestionar cobranza
        OPERADOR,   // Operaciones básicas
        CLIENT      // Cliente final
    }
    
    // Enum para estados
    public enum UserStatus {
        ACTIVE,     // Usuario activo
        INACTIVE,   // Usuario inactivo temporalmente
        SUSPENDED,  // Usuario suspendido
        DELETED     // Usuario eliminado (soft delete)
    }
    
    // Constructors
    public User() {}
    
    public User(String email, String password, String fullName, UserRole role) {
        this.email = email;
        this.password = password;
        this.fullName = fullName;
        this.role = role;
        this.status = UserStatus.ACTIVE;
    }
    
    // Getters and Setters
    public UUID getId() {
        return id;
    }
    
    public void setId(UUID id) {
        this.id = id;
    }
    
    public String getEmail() {
        return email;
    }
    
    public void setEmail(String email) {
        this.email = email;
    }
    
    public String getPassword() {
        return password;
    }
    
    public void setPassword(String password) {
        this.password = password;
    }
    
    public String getFullName() {
        return fullName;
    }
    
    public void setFullName(String fullName) {
        this.fullName = fullName;
    }
    
    public String getPhoneNumber() {
        return phoneNumber;
    }
    
    public void setPhoneNumber(String phoneNumber) {
        this.phoneNumber = phoneNumber;
    }
    
    public UserRole getRole() {
        return role;
    }
    
    public void setRole(UserRole role) {
        this.role = role;
    }
    
    public UserStatus getStatus() {
        return status;
    }
    
    public void setStatus(UserStatus status) {
        this.status = status;
    }
    
    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
    
    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
    
    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }
    
    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }
    
    public LocalDateTime getLastLogin() {
        return lastLogin;
    }
    
    public void setLastLogin(LocalDateTime lastLogin) {
        this.lastLogin = lastLogin;
    }
    
    public String getMagicLinkToken() {
        return magicLinkToken;
    }
    
    public void setMagicLinkToken(String magicLinkToken) {
        this.magicLinkToken = magicLinkToken;
    }
    
    public LocalDateTime getMagicLinkExpiresAt() {
        return magicLinkExpiresAt;
    }
    
    public void setMagicLinkExpiresAt(LocalDateTime magicLinkExpiresAt) {
        this.magicLinkExpiresAt = magicLinkExpiresAt;
    }
    
    public Boolean getRequiresPasswordChange() {
        return requiresPasswordChange;
    }
    
    public void setRequiresPasswordChange(Boolean requiresPasswordChange) {
        this.requiresPasswordChange = requiresPasswordChange;
    }
    
    public String getZone() {
        return zone;
    }
    
    public void setZone(String zone) {
        this.zone = zone;
    }
    
    /**
     * Verifica si el token de magic link ha expirado
     */
    public boolean isMagicLinkExpired() {
        if (magicLinkExpiresAt == null) {
            return true;
        }
        return LocalDateTime.now().isAfter(magicLinkExpiresAt);
    }
    
    /**
     * Verifica si el magic link es válido
     */
    public boolean isValidMagicLink(String token) {
        return token != null && 
               token.equals(this.magicLinkToken) && 
               !isMagicLinkExpired();
    }
}
