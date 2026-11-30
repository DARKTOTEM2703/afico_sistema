package com.afico.infrastructure.application.dto.response;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class MessageResponse {
    
    private boolean success;
    private String message;
    
    public MessageResponse(String message) {
        this.success = true;
        this.message = message;
    }
}
