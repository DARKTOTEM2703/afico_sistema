package com.afico.infrastructure.adapter.in.web;

import com.afico.infrastructure.adapter.in.web.dto.request.ChangeOwnPasswordRequest;
import com.afico.infrastructure.adapter.in.web.dto.request.ChangePasswordRequest;
import com.afico.infrastructure.adapter.in.web.dto.request.ForgotPasswordRequest;
import com.afico.infrastructure.adapter.in.web.dto.request.LoginRequest;
import com.afico.infrastructure.adapter.in.web.dto.request.RefreshTokenRequest;
import com.afico.infrastructure.adapter.in.web.dto.response.AuthResponse;
import com.afico.infrastructure.adapter.in.web.dto.response.MessageResponse;
import com.afico.infrastructure.security.ClientIpResolver;
import com.afico.infrastructure.service.AuthService;
import com.afico.infrastructure.service.PasswordRecoveryService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService auth;
    private final PasswordRecoveryService recovery;
    private final ClientIpResolver clientIp;

    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest body, HttpServletRequest request) {
        return auth.login(body.email(), body.password(), request);
    }

    @PostMapping("/refresh")
    public AuthResponse refresh(@Valid @RequestBody RefreshTokenRequest body, HttpServletRequest request) {
        return auth.refresh(body.refreshToken(), request);
    }

    @GetMapping("/me")
    public AuthResponse.UserData me(Authentication session) {
        return auth.me(session.getName());
    }

    /** El token de renovación es la credencial: funciona aunque el de acceso ya haya vencido. */
    @PostMapping("/logout")
    public MessageResponse logout(@Valid @RequestBody RefreshTokenRequest body) {
        auth.logout(body.refreshToken());
        return new MessageResponse("Sesión cerrada exitosamente");
    }

    /** Solo la cuenta propia. */
    @PostMapping("/logout-all")
    public MessageResponse logoutAll(Authentication session) {
        auth.logoutEverywhere(session.getName());
        return new MessageResponse("Todas las sesiones han sido cerradas");
    }

    /** Responde lo mismo exista o no la cuenta. */
    @PostMapping("/forgot-password")
    public MessageResponse forgotPassword(@Valid @RequestBody ForgotPasswordRequest body, HttpServletRequest request) {
        recovery.request(body.email(), clientIp.resolve(request));
        return new MessageResponse("Si el correo pertenece a una cuenta activa, recibirás un enlace para crear una nueva contraseña.");
    }

    /** Desde el enlace del correo: activar la cuenta o recuperar el acceso. */
    @PostMapping("/change-password")
    public MessageResponse changePassword(@Valid @RequestBody ChangePasswordRequest body, HttpServletRequest request) {
        auth.changePasswordWithLink(body.token(), body.newPassword(), request);
        return new MessageResponse("Contraseña cambiada exitosamente");
    }

    @PostMapping("/change-password-authenticated")
    public MessageResponse changeOwnPassword(@Valid @RequestBody ChangeOwnPasswordRequest body, Authentication session) {
        auth.changeOwnPassword(session.getName(), body.currentPassword(), body.newPassword());
        return new MessageResponse("Contraseña actualizada exitosamente");
    }
}
