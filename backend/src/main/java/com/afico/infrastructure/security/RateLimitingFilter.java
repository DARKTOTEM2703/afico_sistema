package com.afico.infrastructure.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Límite de peticiones por IP y minuto, compartido entre instancias. */
@Slf4j
@Component
public class RateLimitingFilter extends OncePerRequestFilter {

    private static final long MINUTE_MS = 60_000;

    private final int maxRequestsPerMinute;
    private final ClientIpResolver clientIp;
    private final RequestCounter counter;

    /** IP ya rechazada → minuto del rechazo: quien insiste no genera una escritura en la base por cada intento. */
    private final Map<String, Long> blocked = new ConcurrentHashMap<>();

    public RateLimitingFilter(@Value("${app.security.rate-limit.requests-per-minute:300}") int maxRequestsPerMinute,
                              ClientIpResolver clientIp, RequestCounter counter) {
        this.maxRequestsPerMinute = maxRequestsPerMinute;
        this.clientIp = clientIp;
        this.counter = counter;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return request.getRequestURI().substring(request.getContextPath().length()).startsWith("/actuator/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (allows(clientIp.resolve(request))) {
            chain.doFilter(request, response);
            return;
        }
        response.setStatus(429);
        response.setHeader("Retry-After", "60");
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write("{\"message\": \"Demasiadas solicitudes. Espere un minuto e intente de nuevo.\"}");
    }

    private boolean allows(String ip) {
        long minute = System.currentTimeMillis() / MINUTE_MS;
        if (blocked.getOrDefault(ip, -1L) == minute) {
            return false;
        }
        try {
            if (counter.increment(ip) <= maxRequestsPerMinute) {
                return true;
            }
        } catch (DataAccessException e) {
            // El límite es una protección adicional: si no se puede contar, no debe tirar el servicio
            log.error("No se pudo contar la petición: {}", e.getMessage());
            return true;
        }
        blocked.values().removeIf(blockedAt -> blockedAt < minute);
        blocked.put(ip, minute);
        return false;
    }
}
