package com.afico.infrastructure.security;

import com.afico.infrastructure.adapter.in.web.UserController;
import com.afico.domain.service.UserService;
import com.afico.infrastructure.config.SecurityConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Verifica que los roles del JWT se traducen a ROLE_* y que la política de rutas se aplica. */
@WebMvcTest(controllers = UserController.class, properties = {
        "spring.web.cors.allowed-origins=http://localhost:3002"})
@org.springframework.test.context.ContextConfiguration(classes = {UserController.class, SecurityConfig.class,
        JwtAuthenticationFilter.class, RateLimitingFilter.class, ClientIpResolver.class, RoleAuthorizationTest.Boot.class})
class RoleAuthorizationTest {

    @org.springframework.boot.autoconfigure.EnableAutoConfiguration
    @org.springframework.context.annotation.Configuration
    static class Boot {}

    @Autowired MockMvc mvc;
    @MockBean JwtTokenProvider tokenProvider;
    @MockBean UserService userService;

    private void tokenWithRoles(String roles) {
        when(tokenProvider.validateToken("t")).thenReturn(true);
        when(tokenProvider.getUsernameFromToken("t")).thenReturn("u@test.mx");
        when(tokenProvider.getRolesFromToken("t")).thenReturn(roles);
    }

    @Test
    void sinToken_esRechazado() throws Exception {
        mvc.perform(get("/api/v1/users/stats")).andExpect(status().is4xxClientError());
    }

    @Test
    void cobrador_noPuedeCambiarRoles() throws Exception {
        tokenWithRoles("COBRADOR");
        mvc.perform(put("/api/v1/users/11111111-1111-1111-1111-111111111111/role")
                .header("Authorization", "Bearer t").contentType("application/json").content("{}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void cliente_noPuedeListarUsuarios() throws Exception {
        tokenWithRoles("CLIENT");
        mvc.perform(get("/api/v1/users/stats").header("Authorization", "Bearer t"))
                .andExpect(status().isForbidden());
    }

    @Test
    void admin_siPasaLaPoliticaDeRutas() throws Exception {
        tokenWithRoles("ADMIN");
        int s = mvc.perform(get("/api/v1/users/stats").header("Authorization", "Bearer t"))
                .andReturn().getResponse().getStatus();
        org.junit.jupiter.api.Assertions.assertNotEquals(403, s);
        org.junit.jupiter.api.Assertions.assertNotEquals(401, s);
    }

    @Test
    void seedYActuator_noSonPublicos() throws Exception {
        mvc.perform(post("/api/v1/seed/create-test-data")).andExpect(status().is4xxClientError());
        mvc.perform(get("/actuator/env")).andExpect(status().is4xxClientError());
    }
}
