package com.afico.infrastructure.adapter.in.web.dto.response;

import com.afico.domain.model.User;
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
    private String refreshToken;

    @Data
    @AllArgsConstructor
    @NoArgsConstructor
    public static class UserData {
        private String id;
        private String email;
        private String fullName;
        private String role;
        private Boolean requiresPasswordChange;

        public static UserData of(User user) {
            return new UserData(user.getId().toString(), user.getEmail(), user.getFullName(), user.getRole().name(),
                    user.getRequiresPasswordChange());
        }
    }
}

