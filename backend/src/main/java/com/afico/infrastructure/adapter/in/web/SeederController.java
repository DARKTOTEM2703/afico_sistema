package com.afico.infrastructure.adapter.in.web;

import com.afico.domain.model.User;
import com.afico.domain.model.User.UserRole;
import com.afico.domain.model.User.UserStatus;
import com.afico.infrastructure.repository.UserRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

@Slf4j
@org.springframework.context.annotation.Profile("dev")
@RestController
@RequestMapping("/api/v1/seed")
public class SeederController {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    /**
     * Endpoint para crear datos de prueba
     * POST /api/v1/seed/create-test-data
     */
    @PostMapping("/create-test-data")
    public ResponseEntity<?> createTestData() {
        try {
            // Limpiar cobradores existentes
            userRepository.deleteByRole(UserRole.COBRADOR);
            log.info("🧹 Cobradores eliminados");

            // Crear cobradores de prueba
            String[] cobradores = {
                "Juan Rodríguez",
                "María Pérez",
                "Carlos López",
                "Ana García",
                "Diego Martínez"
            };

            for (int i = 0; i < cobradores.length; i++) {
                User cobrador = new User();
                cobrador.setEmail("cobrador" + (i + 1) + "@afico.local");
                cobrador.setPassword(passwordEncoder.encode("cobrador123456"));
                cobrador.setFullName(cobradores[i]);
                cobrador.setPhoneNumber("+52 555 " + String.format("%08d", 1000000 + i));
                cobrador.setRole(UserRole.COBRADOR);
                cobrador.setStatus(UserStatus.ACTIVE);
                cobrador.setZone("Zona " + (char)('A' + i));
                
                userRepository.save(cobrador);
                log.info("✅ Cobrador creado: {} ({})", cobradores[i], cobrador.getEmail());
            }

            return ResponseEntity.ok(new SeederResponse(true, "Datos de prueba creados exitosamente: " + cobradores.length + " cobradores"));

        } catch (Exception e) {
            log.error("❌ Error al crear datos de prueba: {}", e.getMessage(), e);
            return ResponseEntity.status(500).body(new SeederResponse(false, "Error: " + e.getMessage()));
        }
    }

    // DTO para respuesta
    public static class SeederResponse {
        public boolean success;
        public String message;

        public SeederResponse(boolean success, String message) {
            this.success = success;
            this.message = message;
        }

        public boolean isSuccess() {
            return success;
        }

        public String getMessage() {
            return message;
        }
    }
}
