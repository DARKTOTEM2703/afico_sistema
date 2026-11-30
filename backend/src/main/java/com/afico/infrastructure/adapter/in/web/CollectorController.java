package com.afico.infrastructure.adapter.in.web;

import com.afico.domain.exception.*;

import com.afico.domain.model.User;
import com.afico.infrastructure.adapter.out.persistence.repository.UserJpaRepository;
import com.afico.infrastructure.application.dto.request.CreateCollectorRequest;
import com.afico.infrastructure.application.dto.response.CollectorResponse;
import com.afico.infrastructure.application.dto.response.MessageResponse;
import com.afico.infrastructure.application.service.EmailService;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@RestController
@RequestMapping("/api/v1/collectors")
public class CollectorController {
    
    @Autowired
    private UserJpaRepository userRepository;
    
    @Autowired
    private PasswordEncoder passwordEncoder;
    
    @Autowired
    private EmailService emailService;
    
    /**
     * Crear nuevo cobrador (Solo ADMIN y SECRETARIA)
     * POST /api/collectors
     */
    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'GERENTE', 'OPERADOR')")
    public ResponseEntity<CollectorResponse> createCollector(
            @Valid @RequestBody CreateCollectorRequest request) {
        
        try {
            // 1. Validar que el email no exista
            if (userRepository.existsByEmail(request.getEmail())) {
                return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(new CollectorResponse(false, "Email ya registrado", null));
            }
            
            // 2. Generar contraseña temporal segura
            String temporaryPassword = generateSecurePassword(16);
            
            // 3. Generar token para Magic Link (UUID)
            String magicLinkToken = UUID.randomUUID().toString();
            
            // 4. Crear usuario COBRADOR
            User collector = new User();
            collector.setEmail(request.getEmail());
            collector.setFullName(request.getFullName());
            collector.setPhoneNumber(request.getPhoneNumber());
            collector.setZone(request.getZone());
            collector.setRole(User.UserRole.COBRADOR);
            collector.setStatus(User.UserStatus.ACTIVE);
            collector.setPassword(passwordEncoder.encode(temporaryPassword));
            collector.setMagicLinkToken(magicLinkToken);
            collector.setMagicLinkExpiresAt(LocalDateTime.now().plusHours(24));
            collector.setRequiresPasswordChange(true); // Obligar cambio en primer login
            
            User savedCollector = userRepository.save(collector);
            
            log.info("✅ Cobrador creado: {} ({})", savedCollector.getFullName(), savedCollector.getEmail());
            
            // 5. Enviar email con credenciales y magic link
            try {
                emailService.sendCollectorWelcomeEmail(
                    savedCollector.getEmail(),
                    savedCollector.getFullName(),
                    temporaryPassword,
                    magicLinkToken
                );
                log.info("📧 Email enviado a {}", savedCollector.getEmail());
            } catch (Exception e) {
                log.error("❌ Error enviando email: {}", e.getMessage());
                // No fallar la creación si el email falla
            }
            
            return ResponseEntity.status(HttpStatus.CREATED)
                .body(new CollectorResponse(true, "Cobrador creado exitosamente", 
                    new CollectorResponse.CollectorData(
                        savedCollector.getId().toString(),
                        savedCollector.getFullName(),
                        savedCollector.getEmail(),
                        savedCollector.getPhoneNumber(),
                        savedCollector.getZone(),
                        savedCollector.getStatus().toString(),
                        savedCollector.getRole().toString(),
                        savedCollector.getCreatedAt(),
                        savedCollector.getLastLogin(),
                        savedCollector.getRequiresPasswordChange()
                    )));
            
        } catch (Exception e) {
            log.error("❌ Error creando cobrador: {}", e.getMessage(), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(new CollectorResponse(false, "Error al crear cobrador", null));
        }
    }
    
    /**
     * Obtener todos los cobradores
     * GET /api/collectors
     */
    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'GERENTE', 'OPERADOR')")
    public ResponseEntity<List<CollectorResponse>> getAllCollectors() {
        List<User> collectors = userRepository.findByRole(User.UserRole.COBRADOR);
        List<CollectorResponse> responses = collectors.stream()
            .map(CollectorResponse::fromUser)
            .collect(Collectors.toList());
        return ResponseEntity.ok(responses);
    }
    
    /**
     * Obtener cobradores activos
     * GET /api/collectors/active
     */
    @GetMapping("/active")
    @PreAuthorize("hasAnyRole('ADMIN', 'GERENTE', 'OPERADOR')")
    public ResponseEntity<List<CollectorResponse>> getActiveCollectors() {
        List<User> collectors = userRepository.findActiveCollectors();
        List<CollectorResponse> responses = collectors.stream()
            .map(CollectorResponse::fromUser)
            .collect(Collectors.toList());
        return ResponseEntity.ok(responses);
    }
    
    /**
     * Obtener cobradores por zona
     * GET /api/collectors/zone/{zone}
     */
    @GetMapping("/zone/{zone}")
    @PreAuthorize("hasAnyRole('ADMIN', 'GERENTE', 'OPERADOR')")
    public ResponseEntity<List<CollectorResponse>> getCollectorsByZone(@PathVariable String zone) {
        List<User> collectors = userRepository.findCollectorsByZone(zone);
        List<CollectorResponse> responses = collectors.stream()
            .map(CollectorResponse::fromUser)
            .collect(Collectors.toList());
        return ResponseEntity.ok(responses);
    }
    
    /**
     * Obtener cobrador por ID
     * GET /api/collectors/{id}
     */
    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'GERENTE', 'OPERADOR')")
    public ResponseEntity<CollectorResponse> getCollectorById(@PathVariable UUID id) {
        return userRepository.findById(id)
            .map(user -> ResponseEntity.ok(CollectorResponse.fromUser(user)))
            .orElseGet(() -> ResponseEntity.notFound().build());
    }
    
    /**
     * Solicitar recuperación de contraseña (enviar nuevo magic link)
     * POST /api/collectors/{id}/reset-password
     */
    @PostMapping("/{id}/reset-password")
    @PreAuthorize("hasAnyRole('ADMIN', 'GERENTE', 'OPERADOR')")
    public ResponseEntity<MessageResponse> requestPasswordReset(@PathVariable UUID id) {
        try {
            User user = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Cobrador no encontrado"));
            
            // Generar nuevo magic link token
            String magicLinkToken = UUID.randomUUID().toString();
            user.setMagicLinkToken(magicLinkToken);
            user.setMagicLinkExpiresAt(LocalDateTime.now().plusHours(24));
            user.setRequiresPasswordChange(true);
            
            userRepository.save(user);
            
            // Enviar email con nuevo link
            try {
                emailService.sendPasswordResetEmail(user.getEmail(), user.getFullName(), magicLinkToken);
                log.info("✅ Email de recuperación enviado a {}", user.getEmail());
            } catch (Exception e) {
                log.error("❌ Error enviando email de recuperación: {}", e.getMessage());
            }
            
            return ResponseEntity.ok(new MessageResponse(true, 
                "Email de recuperación enviado a " + user.getEmail()));
            
        } catch (DomainException e) {
            throw e;
        } catch (Exception e) {
            log.error("❌ Error en recuperación: {}", e.getMessage());
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(new MessageResponse(false, "No se pudo procesar la recuperación"));
        }
    }
    
    /**
     * Generar contraseña segura aleatoria
     */
    private String generateSecurePassword(int length) {
        String chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789!@#$%^&*";
        StringBuilder password = new StringBuilder();
        java.security.SecureRandom random = new java.security.SecureRandom();
        for (int i = 0; i < length; i++) {
            password.append(chars.charAt(random.nextInt(chars.length())));
        }
        return password.toString();
    }
}
