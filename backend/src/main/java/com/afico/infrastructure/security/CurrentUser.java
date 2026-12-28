package com.afico.infrastructure.security;

import com.afico.domain.exception.ForbiddenOperationException;
import com.afico.domain.exception.InvalidTokenException;
import com.afico.domain.model.User;
import com.afico.infrastructure.adapter.out.persistence.repository.UserJpaRepository;
import com.afico.infrastructure.adapters.out.persistence.entity.Loan;
import com.afico.infrastructure.adapters.out.persistence.repository.LoanRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

import java.util.UUID;

/** Usuario de la sesión y alcance de su cartera: un cobrador solo ve lo que tiene asignado. */
@Component
@RequiredArgsConstructor
public class CurrentUser {

    private final UserJpaRepository users;
    private final LoanRepository loans;

    public User from(Authentication authentication) {
        return users.findByEmail(authentication.getName())
                .filter(user -> user.getStatus() == User.UserStatus.ACTIVE)
                .orElseThrow(() -> new InvalidTokenException("La sesión ya no es válida"));
    }

    /** @return id del cobrador al que se limita la consulta, o null si el usuario ve toda la cartera */
    public UUID portfolioScope(Authentication authentication) {
        User user = from(authentication);
        return user.getRole() == User.UserRole.COBRADOR ? user.getId() : null;
    }

    public void requireAccess(Authentication authentication, Loan loan) {
        UUID scope = portfolioScope(authentication);
        if (scope != null && (loan.getCollector() == null || !scope.equals(loan.getCollector().getId()))) {
            throw new ForbiddenOperationException("Este préstamo no está asignado a usted");
        }
    }

    public void requireAccessToClient(Authentication authentication, Long clientId) {
        UUID scope = portfolioScope(authentication);
        if (scope != null && !loans.existsByClientIdAndCollectorId(clientId, scope)) {
            throw new ForbiddenOperationException("Este cliente no está en su cartera");
        }
    }
}
