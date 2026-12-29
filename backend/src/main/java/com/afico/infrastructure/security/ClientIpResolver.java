package com.afico.infrastructure.security;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Collections;

/**
 * IP real de quien llama. Los encabezados los puede escribir cualquiera, así que solo se cree en:
 * la IP que informa nuestra web, si demuestra ser ella con la llave compartida; y las entradas de X-Forwarded-For
 * que agregan nuestros propios proxies, que son las últimas de la lista.
 */
@Component
public class ClientIpResolver {

    public static final String WEB_KEY_HEADER = "X-Afico-Web-Key";
    public static final String CLIENT_IP_HEADER = "X-Afico-Client-Ip";

    private final int trustedProxies;
    private final byte[] webKey;

    public ClientIpResolver(@Value("${app.security.trusted-proxies:0}") int trustedProxies,
                            @Value("${app.security.web-proxy-key:}") String webKey) {
        this.trustedProxies = trustedProxies;
        this.webKey = webKey.getBytes(StandardCharsets.UTF_8);
    }

    public String resolve(HttpServletRequest request) {
        String reported = request.getHeader(CLIENT_IP_HEADER);
        if (reported != null && !reported.isBlank() && comesFromWeb(request)) {
            return reported.trim();
        }
        String[] hops = String.join(",", Collections.list(request.getHeaders("X-Forwarded-For"))).split(",");
        int index = hops.length - trustedProxies;
        if (trustedProxies <= 0 || index < 0 || hops[index].isBlank()) {
            return request.getRemoteAddr();
        }
        return hops[index].trim();
    }

    private boolean comesFromWeb(HttpServletRequest request) {
        String key = request.getHeader(WEB_KEY_HEADER);
        return webKey.length > 0 && key != null
                && MessageDigest.isEqual(webKey, key.getBytes(StandardCharsets.UTF_8));
    }
}
