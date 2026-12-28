package com.afico.infrastructure.adapter.in.web;

import com.afico.infrastructure.application.service.PortfolioSummaryService;
import com.afico.infrastructure.application.service.PortfolioSummaryService.PortfolioSummary;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/insights/portfolio-summary")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'GERENTE', 'OPERADOR')")
@Tag(name = "Análisis con IA", description = "Resumen ejecutivo de la cartera")
public class InsightsController {

    private final PortfolioSummaryService summaries;

    @GetMapping
    @Operation(summary = "Indica si el resumen con IA está activado")
    public Map<String, Boolean> status() {
        return Map.of("enabled", summaries.isEnabled());
    }

    @PostMapping
    @Operation(summary = "Generar el resumen", description = "Llamada con costo; se reutiliza si la cartera no cambió")
    public PortfolioSummary summarize() {
        return summaries.summarize();
    }
}
