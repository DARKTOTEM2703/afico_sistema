package com.afico.infrastructure.config;

import com.afico.infrastructure.security.JwtAuthenticationFilter;
import com.afico.infrastructure.security.RateLimitingFilter;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import java.util.Arrays;
import java.util.List;

/**
 * SecurityConfig - Security Configuration
 * Configures JWT, CORS, and password encoding for the Afico Core Banking system.
 */
@Configuration
@EnableWebSecurity
@org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity
public class SecurityConfig {

    @Value("${spring.web.cors.allowed-origins}")
    private String corsAllowedOrigins;

    @Autowired
    private JwtAuthenticationFilter jwtAuthenticationFilter;

    @Autowired
    private RateLimitingFilter rateLimitingFilter;

    /**
     * Password encoder bean using BCrypt
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /**
     * HTTP Security configuration
     * JWT Authentication enabled with role-based access control
     */
    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            .cors(cors -> cors.configurationSource(corsConfigurationSource()))
            .csrf(csrf -> csrf.disable())
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            // 401 = token ausente o vencido (el cliente renueva la sesión); 403 = autenticado pero sin permiso
            .exceptionHandling(errors -> errors.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
            .authorizeHttpRequests(authz -> authz
                // Public access to Swagger/OpenAPI documentation
                .requestMatchers(
                    "/swagger-ui.html",
                    "/swagger-ui/**",
                    "/v3/api-docs/**",
                    "/api-docs",
                    "/api-docs/**"
                ).permitAll()
                // Public access to health and actuator endpoints
                .requestMatchers("/actuator/health", "/actuator/health/**", "/actuator/info").permitAll()
                // Resto de actuator (env, metrics, caches...) solo ADMIN
                .requestMatchers("/actuator/**").hasRole("ADMIN")
                // Public authentication endpoints (except /me which requires auth)
                .requestMatchers(
                    "/api/v1/auth/login",
                    "/api/v1/auth/refresh",
                    "/api/v1/auth/logout", // el refresh token del cuerpo es la credencial
                    "/api/v1/auth/forgot-password",
                    "/api/v1/auth/verify-magic-link",
                    "/api/v1/auth/change-password"
                ).permitAll()
                // Webhook de Mercado Pago: sin JWT; la firma se valida en el controlador
                .requestMatchers(HttpMethod.POST, "/api/v1/payments/mercadopago/webhook").permitAll()
                // Portal del cliente: el token UUID del magic link es la credencial (solo lectura)
                .requestMatchers(HttpMethod.GET,
                    "/api/v1/clients/magic-link/*",
                    "/api/v1/loans/by-magic-link/*",
                    "/api/v1/payments/by-magic-link/*").permitAll()
                // Listado general de pagos: sin cobradores
                .requestMatchers(HttpMethod.GET, "/api/v1/payments")
                    .hasAnyRole("ADMIN", "GERENTE", "OPERADOR")
                // Herramientas de desarrollo (además solo existen con perfil dev)
                .requestMatchers("/api/v1/seed/**", "/api/v1/data-generator/**").hasRole("ADMIN")
                // Usuarios: cambio de rol/estado/contraseña y listados solo ADMIN
                .requestMatchers("/api/v1/users/**").hasRole("ADMIN")
                // Solicitudes de préstamo: clientes y personal
                .requestMatchers("/api/v1/loans/applications/**").hasAnyRole("ADMIN", "GERENTE", "OPERADOR", "CLIENT")
                // Mercado Pago (crear preferencia/pagar): el rol lo decide @PreAuthorize en el controlador
                .requestMatchers("/api/v1/payments/mercadopago/**").authenticated()
                // Cartera: solo personal (CLIENT sin acceso hasta tener regla de propiedad)
                .requestMatchers("/api/v1/loans/**", "/api/v1/clients/**",
                    "/api/v1/payments/**").hasAnyRole("ADMIN", "GERENTE", "OPERADOR", "COBRADOR")
                // /me requires authentication
                .requestMatchers("/api/v1/auth/me").authenticated()
                // Admin endpoints require ADMIN role
                .requestMatchers("/api/v1/admin/**").hasRole("ADMIN")
                // Collector endpoints require COLLECTOR role
                .requestMatchers("/api/v1/collector/**").hasRole("COBRADOR")
                // Client endpoints require CLIENT role
                .requestMatchers("/api/v1/client/**").hasRole("CLIENT")
                // All other requests require authentication
                .anyRequest().authenticated()
            )
            // Add JWT filter FIRST to authenticate the user
            .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class)
            // El límite de peticiones va antes: abrir la sesión consulta la base
            .addFilterBefore(rateLimitingFilter, JwtAuthenticationFilter.class);

        return http.build();
    }

    /**
     * CORS configuration for cross-origin requests
     * Reads allowed origins from environment variable for flexibility
     */
    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        
        // Parse allowed origins from environment variable
        List<String> allowedOrigins = Arrays.asList(corsAllowedOrigins.split(","));
        configuration.setAllowedOrigins(allowedOrigins);
        
        configuration.setAllowedMethods(Arrays.asList("GET", "POST", "PUT", "DELETE", "OPTIONS", "PATCH"));
        configuration.setAllowedHeaders(Arrays.asList("*"));
        configuration.setExposedHeaders(List.of("X-Total-Count"));
        configuration.setAllowCredentials(true);
        configuration.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }
}
