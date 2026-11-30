package com.afico.infrastructure.application.dto.response;

import com.afico.domain.model.User;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class CollectorResponse {
    
    private boolean success;
    private String message;
    private CollectorData data;
    
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CollectorData {
        private String id;
        private String fullName;
        private String email;
        private String phoneNumber;
        private String zone;
        private String status;
        private String role;
        private LocalDateTime createdAt;
        private LocalDateTime lastLogin;
        private Boolean requiresPasswordChange;
    }
    
    public static CollectorResponse fromUser(User user) {
        CollectorData data = new CollectorData();
        data.setId(user.getId().toString());
        data.setFullName(user.getFullName());
        data.setEmail(user.getEmail());
        data.setPhoneNumber(user.getPhoneNumber());
        data.setZone(user.getZone());
        data.setStatus(user.getStatus().toString());
        data.setRole(user.getRole().toString());
        data.setCreatedAt(user.getCreatedAt());
        data.setLastLogin(user.getLastLogin());
        data.setRequiresPasswordChange(user.getRequiresPasswordChange());
        
        return new CollectorResponse(true, "Datos del cobrador", data);
    }
}
