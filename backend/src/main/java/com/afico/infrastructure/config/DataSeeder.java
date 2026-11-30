package com.afico.infrastructure.config;

import com.afico.domain.model.User;
import com.afico.domain.model.User.UserRole;
import com.afico.domain.model.User.UserStatus;
import com.afico.infrastructure.repository.UserRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDateTime;
import java.util.Random;

/**
 * DataSeeder - Inicializa datos críticos del sistema
 * 
 * IMPORTANTE: Este script crea el primer usuario ADMIN si no existe.
 * Solo se ejecuta UNA VEZ durante el primer arranque del sistema.
 * 
 * FLUJO DE CUENTAS:
 * 1. Desarrollador: Ejecuta este script para crear la cuenta del dueño (ADMIN)
 * 2. Dueño/Admin: Hace login y DEBE cambiar su contraseña inmediatamente
 * 3. Dueño/Admin: Crea cuentas de empleados (gerentes, operadores, cobradores) desde el panel web
 * 4. Clientes: Se autoregistran desde la app móvil/web
 * 
 * SEGURIDAD:
 * - La contraseña inicial está en application.properties (CAMBIARLA EN PRODUCCIÓN)
 * - El sistema fuerza cambio de contraseña en el primer login del admin
 * - Nunca exponer estas credenciales en el código fuente
 */
@Slf4j
@Configuration
public class DataSeeder {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    // Credenciales iniciales del admin (desde application.properties)
    @Value("${afico.admin.initial-email:admin@example.com}")
    private String initialAdminEmail;

    @Value("${afico.admin.initial-password:ChangeMe123!}")
    private String initialAdminPassword;

    @Value("${afico.admin.initial-name:Administrador AFICO}")
    private String initialAdminName;

    @Value("${afico.seed.enabled:true}")
    private boolean seedEnabled;

    /**
     * CommandLineRunner que se ejecuta al iniciar la aplicación
     * Crea el primer usuario ADMIN si no existe ningún usuario en el sistema
     */
    @Bean
    public CommandLineRunner seedDatabase() {
        return args -> {
            if (!seedEnabled) {
                log.info("🔒 DataSeeder deshabilitado. No se crearán usuarios iniciales.");
                return;
            }

            log.info("🌱 Verificando si es necesario inicializar datos...");

            // Solo crear admin si NO hay ningún usuario en el sistema
            long userCount = userRepository.count();
            
            if (userCount == 0) {
                log.warn("⚠️  No se encontraron usuarios en el sistema. Creando usuario ADMIN inicial...");
                createInitialAdmin();
                createTestCobradores();
            } else {
                log.info("✅ Sistema ya tiene {} usuario(s). No se requiere inicialización.", userCount);
            }
        };
    }

    /**
     * Crea el primer usuario ADMIN del sistema
     * Este será el dueño de la empresa o super administrador
     */
    private void createInitialAdmin() {
        try {
            // Hash de la contraseña con BCrypt
            String hashedPassword = passwordEncoder.encode(initialAdminPassword);

            // Crear usuario ADMIN
            User admin = new User();
            admin.setEmail(initialAdminEmail);
            admin.setPassword(hashedPassword);
            admin.setFullName(initialAdminName);
            admin.setPhoneNumber("+52 9990000000"); // Placeholder
            admin.setRole(UserRole.ADMIN);
            admin.setStatus(UserStatus.ACTIVE);

            userRepository.save(admin);

            // Log con instrucciones para el desarrollador
            log.warn("═══════════════════════════════════════════════════════════");
            log.warn("✅ Usuario ADMIN creado exitosamente");
            log.warn("═══════════════════════════════════════════════════════════");
            log.warn("");
            log.warn("📧 Email:    {}", initialAdminEmail);
            log.warn("🔑 Password: *** CREDENCIALES NO LOGEADAS POR SEGURIDAD ***");
            log.warn("");
            log.warn("⚠️  IMPORTANTE - PASOS SIGUIENTES:");
            log.warn("1. Revisa el archivo .env o variables de entorno para obtener la contraseña");
            log.warn("2. El dueño DEBE cambiar su contraseña inmediatamente al primer login");
            log.warn("3. El dueño puede crear cuentas de empleados desde /admin");
            log.warn("4. Los clientes se autoregistran desde la app cliente");
            log.warn("");
            log.warn("🔒 SEGURIDAD:");
            log.warn("- Elimina las credenciales de application.properties");
            log.warn("- Este script solo se ejecuta si no hay usuarios");
            log.warn("- Cambia afico.seed.enabled=false después del primer deploy");
            log.warn("");
            log.warn("═══════════════════════════════════════════════════════════");

        } catch (Exception e) {
            log.error("❌ Error al crear usuario ADMIN inicial: {}", e.getMessage(), e);
            throw new RuntimeException("Fallo al inicializar datos del sistema", e);
        }
    }

    /**
     * Crea cobradores de prueba con datos más realistas
     */
    private void createTestCobradores() {
        try {
            Random random = new Random();
            
            // Datos más realistas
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
                log.info("✅ Cobrador creado: {} ({}) - {}", cobrador[0], cobrador[1], cobrador[2]);
            }
            
            log.info("═══════════════════════════════════════════════════════════");
            log.info("✅ {} cobradores creados exitosamente", cobradores.length);
            log.info("═══════════════════════════════════════════════════════════");

        } catch (Exception e) {
            log.error("❌ Error al crear cobradores de prueba: {}", e.getMessage(), e);
        }
    }

    /**
     * Crea clientes de prueba para las pruebas del sistema
     * NOTA: Los clientes se crean mediante el endpoint de registro o admin dashboard
     * Este método se mantiene para referencia futura cuando integres las entities JPA
     */
    private void createTestClientes() {
        log.info("ℹ️  Los clientes de prueba se pueden crear mediante:");
        log.info("   1. POST /api/v1/auth/register - Auto-registro desde app cliente");
        log.info("   2. Admin Dashboard - Creación manual por administrador");
        log.info("   3. API REST con datos realistas (futuro)");
    }

    /**
     * Crea clientes con préstamos realistas y pagos con intereses
     * NOTA: Método para uso futuro cuando migres a usar las entities JPA
     * Actualmente solo se puede crear cobradores sin dependencias de mapeo
     */
    private void createTestClientesWithLoans() {
        log.info("ℹ️  Creación de clientes con préstamos realistas - Próximamente");
        log.info("   Esto requiere integrar las entities JPA con el modelo de dominio");
    }

    /**
     * Crea un préstamo con parámetros realistas - Para uso futuro
     */
    private void createRealisticLoan() {
        log.debug("Función para crear préstamos realistas - Pendiente de implementación");
    }

    /**
     * Crea pagos realistas para un préstamo - Para uso futuro
     */
    private void createRealisticPayments() {
        log.debug("Función para crear pagos realistas - Pendiente de implementación");
    }
}