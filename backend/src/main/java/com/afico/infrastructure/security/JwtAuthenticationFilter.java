package com.afico.infrastructure.security;

import com.afico.domain.model.User;
import com.afico.infrastructure.adapter.out.persistence.repository.UserJpaRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Abre la sesión a partir del JWT. El token solo identifica a la persona: su estado, su rol y si debe cambiar la
 * contraseña se leen de la base en cada petición, así que suspender o degradar una cuenta surte efecto de inmediato.
 */
@Component
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    /** Código que la web reconoce para llevar a la persona a elegir su contraseña. */
    static final String PASSWORD_CHANGE_REQUIRED = "PASSWORD_CHANGE_REQUIRED";
    private static final String BEARER = "Bearer ";
    /** Lo único que puede hacer una cuenta con contraseña temporal. */
    private static final Set<String> ALLOWED_BEFORE_CHANGE = Set.of(
            "/api/v1/auth/me", "/api/v1/auth/change-password-authenticated",
            "/api/v1/auth/login", "/api/v1/auth/refresh", "/api/v1/auth/logout", "/api/v1/auth/logout-all");

    private final JwtTokenProvider tokens;
    private final UserJpaRepository users;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Optional<User> user = activeUser(request);
        if (user.isPresent()) {
            if (user.get().getRequiresPasswordChange() && !ALLOWED_BEFORE_CHANGE.contains(path(request))) {
                rejectUntilPasswordChange(response);
                return;
            }
            authenticate(user.get(), request);
        }
        chain.doFilter(request, response);
    }

    private Optional<User> activeUser(HttpServletRequest request) {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header == null || !header.startsWith(BEARER)) {
            return Optional.empty();
        }
        String token = header.substring(BEARER.length());
        if (!tokens.validateToken(token)) {
            return Optional.empty();
        }
        return users.findByEmail(tokens.getUsernameFromToken(token))
                .filter(user -> user.getStatus() == User.UserStatus.ACTIVE);
    }

    private static String path(HttpServletRequest request) {
        return request.getRequestURI().substring(request.getContextPath().length());
    }

    private static void authenticate(User user, HttpServletRequest request) {
        var authentication = new UsernamePasswordAuthenticationToken(user.getEmail(), null,
                List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole().name())));
        authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
        SecurityContextHolder.getContext().setAuthentication(authentication);
    }

    private static void rejectUntilPasswordChange(HttpServletResponse response) throws IOException {
        response.setStatus(HttpServletResponse.SC_FORBIDDEN);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write("{\"code\": \"" + PASSWORD_CHANGE_REQUIRED
                + "\", \"message\": \"Debe cambiar su contraseña antes de continuar.\"}");
    }
}
