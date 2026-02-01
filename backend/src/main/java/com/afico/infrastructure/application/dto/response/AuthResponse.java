package com.afico.infrastructure.application.dto.response;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class AuthResponse {
    
    private boolean success;
    private String message;
    private String token;
    private UserData user;
    private String refreshToken; // Nuevo campo para refresh token
    
    // Constructor sin refreshToken (para compatibilidad)
    public AuthResponse(boolean success, String message, String token, UserData user) {
        this.success = success;
        this.message = message;
        this.token = token;
        this.user = user;
        this.refreshToken = null;
    }
    
    @Data
    @AllArgsConstructor
    @NoArgsConstructor
    public static class UserData {
        private String id;
        private String email;
        private String fullName;
        private String role;
        private Boolean requiresPasswordChange;
    }
}

