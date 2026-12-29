package com.afico.infrastructure.adapter.in.web;

import com.afico.domain.exception.*;

import com.afico.domain.model.RefreshToken;
import com.afico.domain.model.User;
import com.afico.infrastructure.adapter.out.persistence.repository.UserJpaRepository;
import com.afico.infrastructure.application.dto.request.LoginRequest;
import com.afico.infrastructure.application.dto.request.ChangePasswordRequest;
import com.afico.infrastructure.application.dto.request.ForgotPasswordRequest;
import com.afico.infrastructure.application.dto.request.RefreshTokenRequest;
import com.afico.infrastructure.application.dto.response.AuthResponse;
import com.afico.infrastructure.application.dto.response.MessageResponse;
import com.afico.infrastructure.application.service.PasswordRecoveryService;
import com.afico.infrastructure.application.service.RefreshTokenService;
import com.afico.infrastructure.application.service.RateLimitService;
import com.afico.infrastructure.security.ClientIpResolver;
import com.afico.infrastructure.security.JwtTokenProvider;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;

@Slf4j
@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    @Autowired
    private UserJpaRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Autowired
    private RefreshTokenService refreshTokenService;

    @Autowired
    private RateLimitService rateLimitService;

    @Autowired
    private PasswordRecoveryService passwordRecovery;

    @Autowired
    private ClientIpResolver clientIp;

    /**
     * Login tradicional (email + contraseña) con Rate Limiting y Refresh Token
     * POST /api/auth/login
     */
    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request, HttpServletRequest httpRequest) {
        try {
            // 1. Verificar rate limiting (si está bloqueado)
            if (rateLimitService.isAccountLocked(request.getEmail(), httpRequest)) {
                long remainingMinutes = rateLimitService.getRemainingLockoutTime(request.getEmail(), httpRequest);
                log.warn("Login blocked due to rate limit for: {}", request.getEmail());
                return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                    .body(new AuthResponse(false,
                        "Cuenta bloqueada por múltiples intentos fallidos. Intente nuevamente en " + remainingMinutes + " minutos.",
                        null, null, null));
            }

            // 2. Buscar usuario por email
            // Mismo resultado si el usuario no existe o la clave es errónea (evita enumeración de usuarios)
            User user = userRepository.findByEmail(request.getEmail()).orElse(null);

            // 3. Validar contraseña
            if (user == null || !passwordEncoder.matches(request.getPassword(), user.getPassword())) {
                // Registrar intento fallido
                rateLimitService.recordFailedLoginAttempt(request.getEmail(), httpRequest);
                int remainingAttempts = rateLimitService.getRemainingAttempts(request.getEmail(), httpRequest);

                log.warn("Failed login attempt for: {} - {} attempts remaining", request.getEmail(), remainingAttempts);

                return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(new AuthResponse(false,
                        "Credenciales inválidas. Intentos restantes: " + remainingAttempts,
                        null, null, null));
            }

            // 4. Validar que el usuario está activo
            if (user.getStatus() != User.UserStatus.ACTIVE) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(new AuthResponse(false, "Usuario inactivo", null, null, null));
            }

            // 5. Login exitoso - generar tokens
            org.springframework.security.core.Authentication auth = new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(
                user.getEmail(),
                null,
                java.util.List.of(new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_" + user.getRole().name()))
            );
            String jwtToken = jwtTokenProvider.generateToken(auth);
            RefreshToken refreshToken = refreshTokenService.createRefreshToken(user, httpRequest);

            // 6. Resetear intentos fallidos
            rateLimitService.recordSuccessfulLogin(request.getEmail(), httpRequest);

            // 7. Actualizar último login
            user.setLastLogin(LocalDateTime.now());
            userRepository.save(user);

            // 8. Preparar respuesta con tokens
            log.info("Login successful for user: {}", user.getEmail());

            AuthResponse.UserData userData = new AuthResponse.UserData(
                user.getId().toString(),
                user.getEmail(),
                user.getFullName(),
                user.getRole().name(),
                user.getRequiresPasswordChange()
            );

            return ResponseEntity.ok(new AuthResponse(
                true,
                "Login exitoso",
                jwtToken,
                userData,
                refreshToken.getToken()
            ));

        } catch (DomainException e) {
            throw e;
        } catch (Exception e) {
            log.error("Error during login for {}: {}", request.getEmail(), e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(new AuthResponse(false, "Error en el login", null, null, null));
        }
    }

    /**
     * Refrescar token JWT usando refresh token
     * POST /api/auth/refresh
     */
    @PostMapping("/refresh")
    public ResponseEntity<AuthResponse> refreshToken(@Valid @RequestBody RefreshTokenRequest request,
                                                     HttpServletRequest httpRequest) {
        try {
            String refreshTokenValue = request.getRefreshToken();

            // 1. Buscar y validar refresh token
            RefreshToken refreshToken = refreshTokenService.findByToken(refreshTokenValue)
                .orElseThrow(() -> new InvalidTokenException("Refresh token inválido"));

            // 2. Verificar expiración
            if (!refreshTokenService.verifyExpiration(refreshToken)) {
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(new AuthResponse(false, "Refresh token expirado. Por favor inicie sesión nuevamente.",
                          null, null, null));
            }

            User user = refreshToken.getUser();

            // 3. Verificar que el usuario sigue activo
            if (user.getStatus() != User.UserStatus.ACTIVE) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(new AuthResponse(false, "Usuario inactivo", null, null, null));
            }

            // 4. Rotar el refresh token (mejor práctica de seguridad)
            RefreshToken newRefreshToken = refreshTokenService.rotateToken(refreshToken, httpRequest);

            // 5. Generar nuevo JWT
            org.springframework.security.core.Authentication auth = new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(
                user.getEmail(),
                null,
                java.util.List.of(new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_" + user.getRole().name()))
            );
            String newJwtToken = jwtTokenProvider.generateToken(auth);

            // 6. Actualizar último login
            user.setLastLogin(LocalDateTime.now());
            userRepository.save(user);

            log.info("Token refreshed successfully for user: {}", user.getEmail());

            AuthResponse.UserData userData = new AuthResponse.UserData(
                user.getId().toString(),
                user.getEmail(),
                user.getFullName(),
                user.getRole().name(),
                user.getRequiresPasswordChange()
            );

            return ResponseEntity.ok(new AuthResponse(
                true,
                "Token renovado exitosamente",
                newJwtToken,
                userData,
                newRefreshToken.getToken()
            ));

        } catch (DomainException e) {
            throw e;
        } catch (Exception e) {
            log.error("Error refreshing token: {}", e.getMessage());
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(new AuthResponse(false, "Error al renovar token", null, null, null));
        }
    }

    /**
     * Obtener información del usuario autenticado
     * GET /api/v1/auth/me
     */
    @GetMapping("/me")
    public ResponseEntity<?> getCurrentUser(org.springframework.security.core.Authentication authentication) {
        try {
            if (authentication == null || !authentication.isAuthenticated()) {
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(new MessageResponse(false, "No autenticado"));
            }

            String email = authentication.getName();
            User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado"));

            AuthResponse.UserData userData = new AuthResponse.UserData(
                user.getId().toString(),
                user.getEmail(),
                user.getFullName(),
                user.getRole().name(),
                user.getRequiresPasswordChange()
            );

            return ResponseEntity.ok(userData);

        } catch (DomainException e) {
            throw e;
        } catch (Exception e) {
            log.error("Error getting current user: {}", e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(new MessageResponse(false, "Error al obtener usuario"));
        }
    }

    /**
     * Logout - revoca el refresh token
     * POST /api/auth/logout
     * Puede recibir un body con refreshToken o solo obtiene datos del JWT autenticado
     */
    @PostMapping("/logout")
    public ResponseEntity<MessageResponse> logout(
            @Valid @RequestBody(required = false) RefreshTokenRequest request,
            Authentication authentication) {
        try {
            // Si viene un refresh token en el body, revocarlo
            if (request != null && request.getRefreshToken() != null) {
                refreshTokenService.revokeToken(request.getRefreshToken());
            } else if (authentication != null) {
                // Si no viene body, obtener el email del JWT autenticado y revocar todos
                String email = authentication.getName();
                User user = userRepository.findByEmail(email)
                    .orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado"));
                refreshTokenService.revokeAllUserTokens(user);
            }
            
            log.info("User logged out successfully");
            return ResponseEntity.ok(new MessageResponse(true, "Sesión cerrada exitosamente"));

        } catch (DomainException e) {
            throw e;
        } catch (Exception e) {
            log.error("Error during logout: {}", e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(new MessageResponse(false, "Error al cerrar sesión"));
        }
    }

    /**
     * Logout global - revoca todos los refresh tokens del usuario
     * POST /api/auth/logout-all
     */
    @PostMapping("/logout-all")
    public ResponseEntity<MessageResponse> logoutAll(Authentication authentication) {
        try {
            String email = authentication.getName(); // solo la propia cuenta
            User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado"));

            refreshTokenService.revokeAllUserTokens(user);
            log.info("All sessions revoked for user: {}", email);

            return ResponseEntity.ok(new MessageResponse(true, "Todas las sesiones han sido cerradas"));

        } catch (DomainException e) {
            throw e;
        } catch (Exception e) {
            log.error("Error during global logout: {}", e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(new MessageResponse(false, "Error al cerrar todas las sesiones"));
        }
    }

    /**
     * Verificar y validar magic link token
     * POST /api/auth/verify-magic-link
     */
    @PostMapping("/verify-magic-link")
    public ResponseEntity<AuthResponse> verifyMagicLink(@RequestParam String token) {
        try {
            // Buscar usuario por magic link token
            User user = userRepository.findByMagicLinkToken(token)
                .orElseThrow(() -> new InvalidTokenException("Token inválido o no encontrado"));

            // Validar que el token no ha expirado
            if (user.isMagicLinkExpired()) {
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(new AuthResponse(false, "Token expirado. Solicita uno nuevo.", null, null));
            }

            // Validar que el usuario está activo
            if (user.getStatus() != User.UserStatus.ACTIVE) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(new AuthResponse(false, "Usuario inactivo", null, null));
            }

            // Generar JWT token temporal (sin limpiar magic link aún)
            org.springframework.security.core.Authentication auth = new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(
                user.getEmail(),
                null,
                java.util.List.of(new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_" + user.getRole().name()))
            );
            String jwtToken = jwtTokenProvider.generateToken(auth);

            log.info("Magic Link validado: {} ({})", user.getFullName(), user.getEmail());

            AuthResponse.UserData userData = new AuthResponse.UserData(
                user.getId().toString(),
                user.getEmail(),
                user.getFullName(),
                user.getRole().toString(),
                user.getRequiresPasswordChange()
            );

            return ResponseEntity.ok(new AuthResponse(true, "Magic Link válido", jwtToken, userData));

        } catch (DomainException e) {
            throw e;
        } catch (Exception e) {
            log.error("Error validando magic link: {}", e.getMessage());
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(new AuthResponse(false, "Magic link inválido o expirado", null, null));
        }
    }

    /**
     * "Olvidé mi contraseña": envía un enlace de un uso. Responde lo mismo exista o no la cuenta.
     * POST /api/auth/forgot-password
     */
    @PostMapping("/forgot-password")
    public ResponseEntity<MessageResponse> forgotPassword(@Valid @RequestBody ForgotPasswordRequest request,
                                                          HttpServletRequest httpRequest) {
        if (!passwordRecovery.request(request.email(), clientIp.resolve(httpRequest))) {
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).header("Retry-After", "60")
                .body(new MessageResponse(false, "Demasiadas solicitudes. Espera un minuto e inténtalo de nuevo."));
        }
        return ResponseEntity.ok(new MessageResponse(true,
            "Si el correo pertenece a una cuenta activa, recibirás un enlace para crear una nueva contraseña."));
    }

    /**
     * Cambiar contraseña (usado después de magic link)
     * POST /api/auth/change-password
     */
    @PostMapping("/change-password")
    public ResponseEntity<MessageResponse> changePassword(
            @Valid @RequestBody ChangePasswordRequest request, HttpServletRequest httpRequest) {

        try {
            // Buscar usuario por magic link token
            User user = userRepository.findByMagicLinkToken(request.getToken())
                .orElseThrow(() -> new InvalidTokenException("Token inválido"));

            // Validar que el token no ha expirado
            if (user.isMagicLinkExpired()) {
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(new MessageResponse(false, "Token expirado"));
            }

            // Validar contraseña temporal (si se proporciona)
            if (request.getTemporaryPassword() != null && !request.getTemporaryPassword().isEmpty()) {
                if (!passwordEncoder.matches(request.getTemporaryPassword(), user.getPassword())) {
                    return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                        .body(new MessageResponse(false, "Contraseña temporal incorrecta"));
                }
            }

            // Validar nueva contraseña
            if (request.getNewPassword().length() < 8) {
                return ResponseEntity.badRequest()
                    .body(new MessageResponse(false, "La contraseña debe tener al menos 8 caracteres"));
            }

            // Actualizar contraseña
            user.setPassword(passwordEncoder.encode(request.getNewPassword()));
            user.setMagicLinkToken(null); // Limpiar magic link
            user.setMagicLinkExpiresAt(null);
            user.setRequiresPasswordChange(false); // Marcar como completado
            userRepository.save(user);
            refreshTokenService.revokeAllUserTokens(user); // cierra las sesiones abiertas con la clave anterior
            rateLimitService.recordSuccessfulLogin(user.getEmail(), httpRequest); // quita el bloqueo por intentos fallidos

            log.info("Contraseña cambiada: {} ({})", user.getFullName(), user.getEmail());

            return ResponseEntity.ok(new MessageResponse(true, "Contraseña cambiada exitosamente"));

        } catch (DomainException e) {
            throw e;
        } catch (Exception e) {
            log.error("Error cambiando contraseña: {}", e.getMessage());
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(new MessageResponse(false, "No se pudo cambiar la contraseña"));
        }
    }

    /**
     * Cambiar contraseña cuando estás autenticado
     * POST /api/auth/change-password-authenticated
     */
    @PostMapping("/change-password-authenticated")
    @org.springframework.security.access.prepost.PreAuthorize("isAuthenticated()")
    public ResponseEntity<MessageResponse> changePasswordAuthenticated(
            @Valid @RequestBody ChangePasswordAuthenticatedRequest request,
            org.springframework.security.core.Authentication authentication) {

        try {
            String email = authentication.getName();
            
            User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado"));

            // Validar contraseña actual
            if (!passwordEncoder.matches(request.getCurrentPassword(), user.getPassword())) {
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(new MessageResponse(false, "Contraseña actual incorrecta"));
            }

            // Validar nueva contraseña
            if (request.getNewPassword().length() < 8) {
                return ResponseEntity.badRequest()
                    .body(new MessageResponse(false, "La contraseña debe tener al menos 8 caracteres"));
            }

            // Actualizar contraseña
            user.setPassword(passwordEncoder.encode(request.getNewPassword()));
            user.setRequiresPasswordChange(false);
            userRepository.save(user);
            refreshTokenService.revokeAllUserTokens(user);

            log.info("Contraseña actualizada: {} ({})", user.getFullName(), user.getEmail());

            return ResponseEntity.ok(new MessageResponse(true, "Contraseña actualizada exitosamente"));

        } catch (DomainException e) {
            throw e;
        } catch (Exception e) {
            log.error("Error actualizando contraseña: {}", e.getMessage());
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(new MessageResponse(false, "No se pudo cambiar la contraseña"));
        }
    }
}

@lombok.Data
class ChangePasswordAuthenticatedRequest {
    @jakarta.validation.constraints.NotBlank
    private String currentPassword;

    @jakarta.validation.constraints.NotBlank
    private String newPassword;
}
