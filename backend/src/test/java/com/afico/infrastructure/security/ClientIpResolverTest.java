package com.afico.infrastructure.security;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.assertj.core.api.Assertions.assertThat;

class ClientIpResolverTest {

    private static MockHttpServletRequest request(String... forwarded) {
        var request = new MockHttpServletRequest();
        request.setRemoteAddr("192.0.2.1");
        for (String value : forwarded) {
            request.addHeader("X-Forwarded-For", value);
        }
        return request;
    }

    @Test
    void sinProxiesIgnoraElEncabezado() {
        assertThat(new ClientIpResolver(0).resolve(request("1.1.1.1"))).isEqualTo("192.0.2.1");
    }

    @Test
    void conUnProxyUsaLaEntradaQueEsteAgregoYNoLaFalsificada() {
        var resolver = new ClientIpResolver(1);
        assertThat(resolver.resolve(request("1.1.1.1, 203.0.113.9"))).isEqualTo("203.0.113.9");
        assertThat(resolver.resolve(request("1.1.1.1", "203.0.113.9"))).isEqualTo("203.0.113.9");
        assertThat(resolver.resolve(request())).isEqualTo("192.0.2.1");
    }
}
