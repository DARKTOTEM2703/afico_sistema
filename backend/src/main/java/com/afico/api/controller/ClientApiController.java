package com.afico.api.controller;

import com.afico.infrastructure.adapters.out.persistence.entity.Client;
import com.afico.infrastructure.adapters.out.persistence.repository.ClientRepository;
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
        List<Client> clients = clientRepository.findAll();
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
    public ResponseEntity<ClientResponse> getClientById(@PathVariable Long id) {
        return clientRepository.findById(id)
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
     * Buscar cliente por código
     */
    @GetMapping("/code/{code}")
    @Operation(summary = "Find client by code", description = "Search client by client code")
    public ResponseEntity<ClientResponse> getClientByCode(@PathVariable String code) {
        return clientRepository.findByClientCode(code)
            .map(client -> ResponseEntity.ok(toClientResponse(client)))
            .orElse(ResponseEntity.notFound().build());
    }
    
    /**
     * Obtener estadísticas de clientes
     */
    @GetMapping("/stats")
    @Operation(summary = "Client statistics", description = "Get client statistics summary")
    public ResponseEntity<Map<String, Object>> getClientStats() {
        List<Client> allClients = clientRepository.findAll();
        long activeCount = clientRepository.countByStatus("ACTIVE");
        
        Map<String, Object> stats = new HashMap<>();
        stats.put("totalClients", allClients.size());
        stats.put("activeClients", activeCount);
        stats.put("newThisMonth", 0);
        
        return ResponseEntity.ok(stats);
    }
    
    // Helper method
    private ClientResponse toClientResponse(Client client) {
        ClientResponse response = new ClientResponse();
        response.setId(client.getId().toString());
        response.setClientCode(client.getClientCode());
        response.setFullName(client.getFullName());
        response.setEmail(client.getEmail());
        response.setPhoneNumber(client.getPhone());
        response.setAddress(client.getAddress());
        response.setCity(client.getCity());
        response.setState(client.getState());
        response.setStatus(client.getStatus());
        response.setGeoLat(client.getLatitude() != null ? client.getLatitude().doubleValue() : null);
        response.setGeoLng(client.getLongitude() != null ? client.getLongitude().doubleValue() : null);
        response.setCreatedAt(client.getCreatedAt() != null ? 
            client.getCreatedAt().toString() : null);
        return response;
    }
    
    // DTO
    public static class ClientResponse {
        private String id;
        private String clientCode;
        private String fullName;
        private String email;
        private String phoneNumber;
        private String address;
        private String city;
        private String state;
        private String status;
        private Double geoLat;
        private Double geoLng;
        private String createdAt;
        
        // Getters and setters
        public String getId() { return id; }
        public void setId(String id) { this.id = id; }
        public String getClientCode() { return clientCode; }
        public void setClientCode(String clientCode) { this.clientCode = clientCode; }
        public String getFullName() { return fullName; }
        public void setFullName(String fullName) { this.fullName = fullName; }
        public String getEmail() { return email; }
        public void setEmail(String email) { this.email = email; }
        public String getPhoneNumber() { return phoneNumber; }
        public void setPhoneNumber(String phoneNumber) { this.phoneNumber = phoneNumber; }
        public String getAddress() { return address; }
        public void setAddress(String address) { this.address = address; }
        public String getCity() { return city; }
        public void setCity(String city) { this.city = city; }
        public String getState() { return state; }
        public void setState(String state) { this.state = state; }
        public String getStatus() { return status; }
        public void setStatus(String status) { this.status = status; }
        public Double getGeoLat() { return geoLat; }
        public void setGeoLat(Double geoLat) { this.geoLat = geoLat; }
        public Double getGeoLng() { return geoLng; }
        public void setGeoLng(Double geoLng) { this.geoLng = geoLng; }
        public String getCreatedAt() { return createdAt; }
        public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
    }
}
