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
}
