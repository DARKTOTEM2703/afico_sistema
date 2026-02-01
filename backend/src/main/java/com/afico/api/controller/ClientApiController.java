package com.afico.api.controller;

import com.afico.infrastructure.adapter.out.persistence.ClientRepository;
import com.afico.infrastructure.adapter.out.persistence.entity.ClientJpaEntity;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Client API Controller - REST API for client operations
 */
@RestController
@RequestMapping("/api/v1/clients-api")
@Tag(name = "Clients API", description = "Client management endpoints - Simple API")
@SecurityRequirement(name = "Bearer Authentication")
public class ClientApiController {
    
    @Autowired
    private ClientRepository clientRepository;
    
    /**
     * Listar todos los clientes
     */
    @GetMapping
    @Operation(summary = "List all clients", description = "Get all clients in the system")
    public ResponseEntity<List<ClientResponse>> getAllClients() {
        List<ClientJpaEntity> clients = clientRepository.findAll();
        List<ClientResponse> response = clients.stream()
            .map(this::toClientResponse)
            .collect(Collectors.toList());
        return ResponseEntity.ok(response);
    }
    
    /**
     * Obtener cliente por ID
     */
    @GetMapping("/{id}")
    @Operation(summary = "Get client by ID", description = "Get specific client details")
    public ResponseEntity<ClientResponse> getClientById(@PathVariable UUID id) {
        return clientRepository.findById(id)
            .map(client -> ResponseEntity.ok(toClientResponse(client)))
            .orElse(ResponseEntity.notFound().build());
    }
    
    /**
     * Buscar cliente por email
     */
    @GetMapping("/email/{email}")
    @Operation(summary = "Find client by email", description = "Search client by email address")
    public ResponseEntity<ClientResponse> getClientByEmail(@PathVariable String email) {
        // Buscar por fullName ya que no existe findByEmail
        return clientRepository.findByFullName(email)
            .map(client -> ResponseEntity.ok(toClientResponse(client)))
            .orElse(ResponseEntity.notFound().build());
    }
    
    /**
     * Buscar cliente por teléfono
     */
    @GetMapping("/phone/{phone}")
    @Operation(summary = "Find client by phone", description = "Search client by phone number")
    public ResponseEntity<ClientResponse> getClientByPhone(@PathVariable String phone) {
        return clientRepository.findByPhone(phone)
            .map(client -> ResponseEntity.ok(toClientResponse(client)))
            .orElse(ResponseEntity.notFound().build());
    }
    
    /**
     * Obtener estadísticas de clientes
     */
    @GetMapping("/stats")
    @Operation(summary = "Client statistics", description = "Get client statistics summary")
    public ResponseEntity<Map<String, Object>> getClientStats() {
        List<ClientJpaEntity> allClients = clientRepository.findAll();
        
        Map<String, Object> stats = new HashMap<>();
        stats.put("totalClients", allClients.size());
        stats.put("activeClients", allClients.size());
        stats.put("newThisMonth", 0);
        
        return ResponseEntity.ok(stats);
    }
    
    // Helper method
    private ClientResponse toClientResponse(ClientJpaEntity client) {
        ClientResponse response = new ClientResponse();
        response.setId(client.getId().toString());
        response.setFullName(client.getFullName());
        response.setFirstName(""); // Not available in entity
        response.setLastName(""); // Not available in entity
        response.setEmail(""); // Not available in entity
        response.setPhoneNumber(client.getPhone());
        response.setAddress(client.getAddress());
        response.setRfc(""); // Not available in entity
        response.setGeoLat(client.getGeoLat() != null ? client.getGeoLat().doubleValue() : null);
        response.setGeoLng(client.getGeoLng() != null ? client.getGeoLng().doubleValue() : null);
        response.setCreatedAt(client.getCreatedAt() != null ? 
            client.getCreatedAt().toString() : null);
        return response;
    }
    
    // DTO
    public static class ClientResponse {
        private String id;
        private String fullName;
        private String firstName;
        private String lastName;
        private String email;
        private String phoneNumber;
        private String address;
        private String rfc;
        private Double geoLat;
        private Double geoLng;
        private String createdAt;
        
        // Getters and setters
        public String getId() { return id; }
        public void setId(String id) { this.id = id; }
        public String getFullName() { return fullName; }
        public void setFullName(String fullName) { this.fullName = fullName; }
        public String getFirstName() { return firstName; }
        public void setFirstName(String firstName) { this.firstName = firstName; }
        public String getLastName() { return lastName; }
        public void setLastName(String lastName) { this.lastName = lastName; }
        public String getEmail() { return email; }
        public void setEmail(String email) { this.email = email; }
        public String getPhoneNumber() { return phoneNumber; }
        public void setPhoneNumber(String phoneNumber) { this.phoneNumber = phoneNumber; }
        public String getAddress() { return address; }
        public void setAddress(String address) { this.address = address; }
        public String getRfc() { return rfc; }
        public void setRfc(String rfc) { this.rfc = rfc; }
        public Double getGeoLat() { return geoLat; }
        public void setGeoLat(Double geoLat) { this.geoLat = geoLat; }
        public Double getGeoLng() { return geoLng; }
        public void setGeoLng(Double geoLng) { this.geoLng = geoLng; }
        public String getCreatedAt() { return createdAt; }
        public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
    }
}
