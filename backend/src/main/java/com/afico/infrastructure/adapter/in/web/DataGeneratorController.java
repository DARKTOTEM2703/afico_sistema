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

import java.util.HashMap;
import java.util.Map;

/**
 * Controlador para generar datos realistas de prueba
 * SOLO PARA DESARROLLO - Debe deshabilitarse en producción
 */
@Slf4j
@org.springframework.context.annotation.Profile("dev")
@RestController
@RequestMapping("/api/v1/data-generator")
public class DataGeneratorController {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    /**
     * Crea cobradores realistas con datos más completos
     */
    @PostMapping("/create-realistic-cobradores")
    public ResponseEntity<?> createRealisticCobradores() {
        try {
            // Limpiar cobradores anteriores
            userRepository.deleteByRole(UserRole.COBRADOR);
            log.info("✅ Cobradores anteriores eliminados");

            // Crear nuevos cobradores realistas
            String[][] cobradores = {
                {"Juan Rodríguez García", "juan.rodriguez@afico.local", "Zona Centro", "9990000000"},
                {"María Pérez López", "maria.perez@afico.local", "Zona Norte", "9990000000"},
                {"Carlos López Martínez", "carlos.lopez@afico.local", "Zona Sur", "9990000000"},
                {"Ana García Sánchez", "ana.garcia@afico.local", "Zona Este", "9990000000"},
                {"Diego Martínez Hernández", "diego.martinez@afico.local", "Zona Oeste", "9990000000"},
                {"Rosa Fernández Díaz", "rosa.fernandez@afico.local", "Zona Noroeste", "9990000000"},
                {"Miguel Hernández Flores", "miguel.hernandez@afico.local", "Zona Sureste", "9990000000"},
                {"Teresa Sánchez García", "teresa.sanchez@afico.local", "Zona Suroeste", "9990000000"}
            };

            int createdCount = 0;
            for (String[] cobrador : cobradores) {
                User user = new User();
                user.setEmail(cobrador[1]);
                user.setPassword(passwordEncoder.encode("cobrador123456"));
                user.setFullName(cobrador[0]);
                user.setPhoneNumber("+52 " + cobrador[3]);
                user.setRole(UserRole.COBRADOR);
                user.setStatus(UserStatus.ACTIVE);
                user.setZone(cobrador[2]);

                userRepository.save(user);
                createdCount++;
                log.info("✅ Cobrador creado: {} ({}) - {}", cobrador[0], cobrador[1], cobrador[2]);
            }

            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("message", "Datos realistas de cobradores creados exitosamente");
            response.put("cobradoresCreados", createdCount);
            response.put("totalCobradores", userRepository.countActiveUsersByRole(UserRole.COBRADOR));

            log.info("═══════════════════════════════════════════════════════════");
            log.info("✅ {} cobradores realistas creados", createdCount);
            log.info("═══════════════════════════════════════════════════════════");

            return ResponseEntity.ok(response);

        } catch (Exception e) {
            log.error("❌ Error creando cobradores realistas: {}", e.getMessage(), e);
            Map<String, Object> error = new HashMap<>();
            error.put("success", false);
            error.put("message", "Error");
            return ResponseEntity.status(500).body(error);
        }
    }

    /**
     * Obtiene estadísticas de cobradores
     */
    @GetMapping("/cobradores-stats")
    public ResponseEntity<?> getCobradoresStats() {
        try {
            long totalCobradores = userRepository.countByRole(UserRole.COBRADOR);
            long activeCobradores = userRepository.countActiveUsersByRole(UserRole.COBRADOR);

            Map<String, Object> stats = new HashMap<>();
            stats.put("totalCobradores", totalCobradores);
            stats.put("activeCobradores", activeCobradores);
            stats.put("inactiveCobradores", totalCobradores - activeCobradores);

            return ResponseEntity.ok(stats);

        } catch (Exception e) {
            log.error("Error obteniendo estadísticas: {}", e.getMessage());
            return ResponseEntity.status(500).body(Map.of("error", "Error interno del servidor"));
        }
    }

    /**
     * Limpia todos los cobradores (usar con cuidado)
     */
    @DeleteMapping("/delete-all-cobradores")
    public ResponseEntity<?> deleteAllCobradores() {
        try {
            long deletedCount = userRepository.deleteByRole(UserRole.COBRADOR);

            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("message", "Todos los cobradores han sido eliminados");
            response.put("cobradoresEliminados", deletedCount);

            log.warn("⚠️  Se eliminaron {} cobradores", deletedCount);

            return ResponseEntity.ok(response);

        } catch (Exception e) {
            log.error("Error eliminando cobradores: {}", e.getMessage());
            return ResponseEntity.status(500).body(Map.of("error", "Error interno del servidor"));
        }
    }
}
