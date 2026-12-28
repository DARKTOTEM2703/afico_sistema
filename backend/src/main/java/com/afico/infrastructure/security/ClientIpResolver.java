package com.afico.infrastructure.security;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Collections;

/**
 * IP real de quien llama. X-Forwarded-For lo puede escribir cualquiera, así que solo se confía en las entradas
 * que agregan nuestros propios proxies, que son las últimas de la lista. Sin proxies configurados se ignora.
 */
@Component
public class ClientIpResolver {

    private final int trustedProxies;

    public ClientIpResolver(@Value("${app.security.trusted-proxies:0}") int trustedProxies) {
        this.trustedProxies = trustedProxies;
    }

    public String resolve(HttpServletRequest request) {
        String[] hops = String.join(",", Collections.list(request.getHeaders("X-Forwarded-For"))).split(",");
        int index = hops.length - trustedProxies;
        if (trustedProxies <= 0 || index < 0 || hops[index].isBlank()) {
            return request.getRemoteAddr();
        }
        return hops[index].trim();
    }
}
