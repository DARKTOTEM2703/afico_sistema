package com.afico.infrastructure.adapter.in.web;

import com.afico.infrastructure.security.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/** Última ubicación de cada cobrador. Se conserva poco tiempo: es un dato personal del empleado. */
@RestController
@RequestMapping("/api/v1/gps")
@RequiredArgsConstructor
@Tag(name = "Rastreo", description = "Ubicación de cobradores en ruta")
public class GpsController {

    private static final int RETENTION_DAYS = 30;

    private final JdbcClient jdbc;
    private final CurrentUser currentUser;
    private final Clock clock;

    @PostMapping("/location")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('COBRADOR')")
    @Transactional
    @Operation(summary = "Reportar mi ubicación")
    public void report(@Valid @RequestBody LocationRequest location, Authentication authentication) {
        UUID collectorId = currentUser.from(authentication).getId();
        LocalDateTime now = LocalDateTime.now(clock);
        jdbc.sql("""
                INSERT INTO collector_locations (collector_id, latitude, longitude, accuracy, timestamp)
                VALUES (?, ?, ?, ?, ?)
                """).params(collectorId, location.latitude(), location.longitude(), location.accuracy(), now).update();
        jdbc.sql("DELETE FROM collector_locations WHERE collector_id = ? AND timestamp < ?")
                .params(collectorId, now.minusDays(RETENTION_DAYS)).update();
    }

    @GetMapping("/collectors")
    @PreAuthorize("hasAnyRole('ADMIN', 'GERENTE', 'OPERADOR')")
    @Transactional(readOnly = true)
    @Operation(summary = "Última ubicación de cada cobrador en las últimas 24 horas")
    public List<CollectorLocation> collectors() {
        return jdbc.sql("""
                SELECT DISTINCT ON (l.collector_id) l.collector_id, u.full_name AS collector_name,
                       l.latitude, l.longitude, l.accuracy, l.timestamp AS updated_at
                FROM collector_locations l JOIN users u ON u.user_id = l.collector_id
                WHERE l.timestamp >= ?
                ORDER BY l.collector_id, l.timestamp DESC
                """).param(LocalDateTime.now(clock).minusDays(1)).query(CollectorLocation.class).list();
    }

    public record LocationRequest(
            @NotNull @DecimalMin("-90") @DecimalMax("90") BigDecimal latitude,
            @NotNull @DecimalMin("-180") @DecimalMax("180") BigDecimal longitude,
            @PositiveOrZero @DecimalMax("99999999") BigDecimal accuracy) {
    }

    public record CollectorLocation(UUID collectorId, String collectorName, BigDecimal latitude, BigDecimal longitude,
                                    BigDecimal accuracy, LocalDateTime updatedAt) {
    }
}
