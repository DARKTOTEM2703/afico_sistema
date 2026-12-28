package com.afico.infrastructure.adapter.in.web;

import com.afico.domain.model.User;
import com.afico.domain.model.User.UserRole;
import com.afico.domain.model.User.UserStatus;
import com.afico.domain.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * User Management Controller
 */
@RestController
@RequestMapping("/api/v1/users")
@Tag(name = "Users", description = "User management endpoints")
@SecurityRequirement(name = "Bearer Authentication")
public class UserController {
    
    @Autowired
    private UserService userService;
    
    /**
     * Listar todos los usuarios
     */
    @GetMapping
    @Operation(summary = "List all users", description = "Get all users in the system")
    public ResponseEntity<List<UserResponse>> getAllUsers() {
        List<User> users = userService.findAll();
        List<UserResponse> response = users.stream()
            .map(this::toUserResponse)
            .collect(Collectors.toList());
        return ResponseEntity.ok(response);
    }
    
    /**
     * Obtener usuario por ID
     */
    @GetMapping("/{id}")
    @Operation(summary = "Get user by ID", description = "Get specific user details")
    public ResponseEntity<?> getUserById(@PathVariable UUID id) {
        return userService.findById(id)
            .map(user -> ResponseEntity.ok(toUserResponse(user)))
            .orElse(ResponseEntity.notFound().build());
    }
    
    /**
     * Listar usuarios por rol
     */
    @GetMapping("/role/{role}")
    @Operation(summary = "List users by role", description = "Get all users with specific role")
    public ResponseEntity<List<UserResponse>> getUsersByRole(@PathVariable String role) {
        try {
            UserRole userRole = UserRole.valueOf(role.toUpperCase());
            List<User> users = userService.findByRole(userRole);
            List<UserResponse> response = users.stream()
                .map(this::toUserResponse)
                .collect(Collectors.toList());
            return ResponseEntity.ok(response);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().build();
        }
    }
    
    /**
     * Crear nuevo usuario
     */
    @PostMapping
    @Operation(summary = "Create user", description = "Create new user with hashed password")
    public ResponseEntity<?> createUser(@Valid @RequestBody CreateUserRequest request) {
        try {
            UserRole role = UserRole.valueOf(request.getRole().toUpperCase());
            User user = userService.createUser(
                request.getEmail(),
                request.getPassword(),
                request.getFullName(),
                role,
                request.getPhoneNumber()
            );
            
            return ResponseEntity.status(HttpStatus.CREATED)
                .body(toUserResponse(user));
        } catch (IllegalArgumentException e) {
            Map<String, String> error = new HashMap<>();
            error.put("error", e.getMessage());
            return ResponseEntity.badRequest().body(error);
        }
    }
    
    /**
     * Actualizar rol de usuario
     */
    @PutMapping("/{id}/role")
    @Operation(summary = "Update user role", description = "Change user role")
    public ResponseEntity<?> updateUserRole(
        @PathVariable UUID id,
        @Valid @RequestBody UpdateRoleRequest request
    ) {
        try {
            UserRole role = UserRole.valueOf(request.getRole().toUpperCase());
            userService.updateRole(id, role);
            return ResponseEntity.ok(Map.of("message", "Role updated successfully"));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest()
                .body(Map.of("error", e.getMessage()));
        }
    }
    
    /**
     * Actualizar estado de usuario
     */
    @PutMapping("/{id}/status")
    @Operation(summary = "Update user status", description = "Change user status")
    public ResponseEntity<?> updateUserStatus(
        @PathVariable UUID id,
        @Valid @RequestBody UpdateStatusRequest request
    ) {
        try {
            UserStatus status = UserStatus.valueOf(request.getStatus().toUpperCase());
            userService.updateStatus(id, status);
            return ResponseEntity.ok(Map.of("message", "Status updated successfully"));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest()
                .body(Map.of("error", e.getMessage()));
        }
    }
    
    /**
     * Cambiar contraseña
     */
    @PutMapping("/{id}/password")
    @Operation(summary = "Change password", description = "Change user password")
    public ResponseEntity<?> changePassword(
        @PathVariable UUID id,
        @Valid @RequestBody ChangePasswordRequest request
    ) {
        try {
            userService.changePassword(id, request.getNewPassword());
            return ResponseEntity.ok(Map.of("message", "Password changed successfully"));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest()
                .body(Map.of("error", e.getMessage()));
        }
    }
    
    /**
     * Estadísticas de usuarios por rol
     */
    @GetMapping("/stats")
    @Operation(summary = "User statistics", description = "Get user counts by role")
    public ResponseEntity<Map<String, Long>> getUserStats() {
        Map<String, Long> stats = new HashMap<>();
        for (UserRole role : UserRole.values()) {
            stats.put(role.name(), userService.countActiveUsersByRole(role));
        }
        return ResponseEntity.ok(stats);
    }
    
    // Helper methods
    private UserResponse toUserResponse(User user) {
        UserResponse response = new UserResponse();
        response.setId(user.getId().toString());
        response.setEmail(user.getEmail());
        response.setFullName(user.getFullName());
        response.setPhoneNumber(user.getPhoneNumber());
        response.setRole(user.getRole().name());
        response.setStatus(user.getStatus().name());
        response.setCreatedAt(user.getCreatedAt().toString());
        response.setLastLogin(user.getLastLogin() != null ? user.getLastLogin().toString() : null);
        return response;
    }
    
    // DTOs
    public static class CreateUserRequest {
        @NotBlank(message = "Email is required")
        @Email(message = "Invalid email format")
        private String email;
        
        @NotBlank(message = "La contraseña es obligatoria")
        @jakarta.validation.constraints.Size(min = 8, max = 72, message = "La contraseña debe tener de 8 a 72 caracteres")
        private String password;
        
        @NotBlank(message = "Full name is required")
        private String fullName;
        
        @NotBlank(message = "Role is required")
        private String role;
        
        private String phoneNumber;
        
        // Getters and setters
        public String getEmail() { return email; }
        public void setEmail(String email) { this.email = email; }
        public String getPassword() { return password; }
        public void setPassword(String password) { this.password = password; }
        public String getFullName() { return fullName; }
        public void setFullName(String fullName) { this.fullName = fullName; }
        public String getRole() { return role; }
        public void setRole(String role) { this.role = role; }
        public String getPhoneNumber() { return phoneNumber; }
        public void setPhoneNumber(String phoneNumber) { this.phoneNumber = phoneNumber; }
    }
    
    public static class UpdateRoleRequest {
        @NotBlank(message = "Role is required")
        private String role;
        
        public String getRole() { return role; }
        public void setRole(String role) { this.role = role; }
    }
    
    public static class UpdateStatusRequest {
        @NotBlank(message = "Status is required")
        private String status;
        
        public String getStatus() { return status; }
        public void setStatus(String status) { this.status = status; }
    }
    
    public static class ChangePasswordRequest {
        @NotBlank(message = "La contraseña es obligatoria")
        @jakarta.validation.constraints.Size(min = 8, max = 72, message = "La contraseña debe tener de 8 a 72 caracteres")
        private String newPassword;
        
        public String getNewPassword() { return newPassword; }
        public void setNewPassword(String newPassword) { this.newPassword = newPassword; }
    }
    
    public static class UserResponse {
        private String id;
        private String email;
        private String fullName;
        private String phoneNumber;
        private String role;
        private String status;
        private String createdAt;
        private String lastLogin;
        
        // Getters and setters
        public String getId() { return id; }
        public void setId(String id) { this.id = id; }
        public String getEmail() { return email; }
        public void setEmail(String email) { this.email = email; }
        public String getFullName() { return fullName; }
        public void setFullName(String fullName) { this.fullName = fullName; }
        public String getPhoneNumber() { return phoneNumber; }
        public void setPhoneNumber(String phoneNumber) { this.phoneNumber = phoneNumber; }
        public String getRole() { return role; }
        public void setRole(String role) { this.role = role; }
        public String getStatus() { return status; }
        public void setStatus(String status) { this.status = status; }
        public String getCreatedAt() { return createdAt; }
        public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
        public String getLastLogin() { return lastLogin; }
        public void setLastLogin(String lastLogin) { this.lastLogin = lastLogin; }
    }
}
