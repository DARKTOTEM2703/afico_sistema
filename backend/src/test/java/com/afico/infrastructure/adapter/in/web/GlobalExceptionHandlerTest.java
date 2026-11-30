package com.afico.infrastructure.adapter.in.web;

import com.afico.domain.exception.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.*;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class GlobalExceptionHandlerTest {

    @RestController
    static class Boom {
        @GetMapping("/nf") void nf() { throw new ResourceNotFoundException("Usuario no encontrado"); }
        @GetMapping("/tok") void tok() { throw new InvalidTokenException("Token inválido"); }
        @GetMapping("/rule") void rule() { throw new BusinessRuleException("Saldo insuficiente"); }
        @GetMapping("/deny") void deny() { throw new AccessDeniedException("x"); }
        @GetMapping("/boom") void boom() { throw new IllegalStateException("password=secreto jdbc://interno"); }
    }

    MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new Boom()).setControllerAdvice(new GlobalExceptionHandler()).build();
    }

    @Test void notFound_404() throws Exception {
        mvc.perform(get("/nf")).andExpect(status().isNotFound())
           .andExpect(jsonPath("$.message").value("Usuario no encontrado"))
           .andExpect(jsonPath("$.success").value(false));
    }

    @Test void invalidToken_401() throws Exception { mvc.perform(get("/tok")).andExpect(status().isUnauthorized()); }
    @Test void businessRule_422() throws Exception { mvc.perform(get("/rule")).andExpect(status().isUnprocessableEntity()); }
    @Test void accessDenied_403() throws Exception { mvc.perform(get("/deny")).andExpect(status().isForbidden()); }

    @Test void inesperado_500_sinDetalleInterno() throws Exception {
        mvc.perform(get("/boom")).andExpect(status().isInternalServerError())
           .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("secreto"))))
           .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("jdbc"))))
           .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.startsWith("Ocurrió un error inesperado")));
    }
}
