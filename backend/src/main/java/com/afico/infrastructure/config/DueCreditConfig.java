package com.afico.infrastructure.config;

import com.afico.application.usecase.LoanAccounts;
import com.afico.domain.model.FinancialMode;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Antes de consultar la cartera aplica el saldo a favor a las cuotas que ya vencieron, para que un cliente
 * con dinero entregado no aparezca atrasado. Se hace al leer porque el servidor puede estar dormido a la
 * hora de una tarea programada.
 */
@Slf4j
@Configuration
@RequiredArgsConstructor
public class DueCreditConfig implements WebMvcConfigurer, HandlerInterceptor {

    private final LoanAccounts accounts;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(this).addPathPatterns(
                "/api/v1/loans/**", "/api/v1/payments/**", "/api/v1/clients/**", "/api/v1/insights/**",
                "/api/v1/simulation/**");
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        response.setHeader("X-Financial-Mode", FinancialMode.CURRENT);
        if ("GET".equals(request.getMethod())) {
            try {
                accounts.applyDueAdvances();
            } catch (RuntimeException e) {
                log.error("No se pudo aplicar el saldo a favor vencido; se reintentará en la siguiente consulta", e);
            }
        }
        return true;
    }
}
