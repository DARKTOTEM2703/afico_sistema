package com.afico.infrastructure.service;

import com.afico.domain.exception.ConflictException;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.UUID;

/**
 * Envíos de alta de préstamo ya atendidos. Va en la misma transacción que el alta: un segundo envío simultáneo
 * espera a que termine el primero, y si el alta falla el identificador queda libre.
 */
@Service
@Transactional(propagation = Propagation.MANDATORY)
@RequiredArgsConstructor
public class LoanRequestRegistry {

    private final JdbcTemplate jdbc;

    /** @return el préstamo que ya creó este envío, o vacío si es la primera vez y queda apartado */
    public Optional<Long> claim(UUID requestId, String fingerprint) {
        if (jdbc.update("INSERT INTO loan_requests (request_id, fingerprint) VALUES (?, ?) ON CONFLICT DO NOTHING",
                requestId, fingerprint) == 1) {
            return Optional.empty();
        }
        return Optional.of(jdbc.queryForObject("SELECT fingerprint, loan_id FROM loan_requests WHERE request_id = ?",
                (row, index) -> {
                    if (!row.getString("fingerprint").equals(fingerprint)) {
                        throw new ConflictException("Este envío ya se usó para otro préstamo; vuelve a abrir el alta");
                    }
                    return row.getLong("loan_id");
                }, requestId));
    }

    public void completed(UUID requestId, Long loanId) {
        jdbc.update("UPDATE loan_requests SET loan_id = ? WHERE request_id = ?", loanId, requestId);
    }
}
