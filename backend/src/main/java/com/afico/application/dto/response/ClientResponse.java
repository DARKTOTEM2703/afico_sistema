package com.afico.application.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * ClientResponse DTO
 * Hexagonal Architecture: Output DTO for client data
 * SRS v2.2: RF-01 (Client management), RF-03 (Audit with map)
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ClientResponse {

    private String id;  // UUID as string
    private String fullName;
    private String email;
    private String phone;
    
    // RF-03: Geolocation for audit
    private String address;
    private Double homeLatitude;
    private Double homeLongitude;
    
    // RF-01: Document management
    private String documentType;
    private String documentNumber;
    private String photoUrl; // S3 URL
    
    private String status; // ACTIVE, INACTIVE, BLACKLISTED
    private Integer totalLoans;
    private Integer activeLoans;
    
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Integer version;
}
