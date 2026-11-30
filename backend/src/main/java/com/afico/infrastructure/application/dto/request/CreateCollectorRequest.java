package com.afico.infrastructure.application.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class CreateCollectorRequest {
    
    @NotBlank(message = "El nombre es requerido")
    private String fullName;
    
    @Email(message = "Email inválido")
    @NotBlank(message = "El email es requerido")
    private String email;
    
    @NotBlank(message = "El teléfono es requerido")
    private String phoneNumber;
    
    @NotBlank(message = "La zona es requerida")
    private String zone;
}
