package com.afico.infrastructure.adapter.out.persistence.repository;

import com.afico.domain.service.DelinquencyPolicy;
import com.afico.infrastructure.adapter.out.persistence.entity.Client;
import com.afico.infrastructure.adapter.out.persistence.entity.Loan;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDate;
import java.util.Locale;
import java.util.UUID;

/** Filtros componibles de los listados. Un filtro null no restringe. */
public final class LoanSpecifications {

    private LoanSpecifications() {
    }

    /** "OPEN" agrupa todo lo que falta por cobrar: activos, vencidos y en incumplimiento. */
    public static Specification<Loan> hasStatus(String status) {
        return (root, query, cb) -> status == null ? null
                : "OPEN".equals(status) ? root.get("status").in(DelinquencyPolicy.COLLECTABLE)
                : cb.equal(root.get("status"), status);
    }

    public static Specification<Loan> ofClient(Long clientId) {
        return (root, query, cb) -> clientId == null ? null : cb.equal(root.get("client").get("id"), clientId);
    }

    public static Specification<Loan> assignedTo(UUID collectorId) {
        return (root, query, cb) -> collectorId == null ? null : cb.equal(root.get("collector").get("id"), collectorId);
    }

    public static Specification<Loan> overdueAt(LocalDate today) {
        return (root, query, cb) -> today == null ? null
                : cb.and(root.get("status").in(DelinquencyPolicy.COLLECTABLE), cb.or(
                        cb.lessThan(cb.coalesce(root.<LocalDate>get("nextPaymentDate"), root.<LocalDate>get("dueDate")),
                                today),
                        cb.notEqual(root.get("status"), "ACTIVE")));
    }

    /** Préstamos por código o por nombre del cliente. */
    public static Specification<Loan> loanMatches(String search) {
        if (search == null || search.isBlank()) {
            return (root, query, cb) -> null;
        }
        String pattern = "%" + search.trim().toLowerCase(Locale.ROOT) + "%";
        return (root, query, cb) -> cb.or(cb.like(cb.lower(root.get("loanCode")), pattern),
                cb.like(cb.lower(root.get("client").get("fullName")), pattern));
    }

    /** Clientes por nombre, código o teléfono. */
    public static Specification<Client> clientMatches(String search) {
        return (root, query, cb) -> {
            if (search == null || search.isBlank()) {
                return null;
            }
            String like = "%" + search.trim().toLowerCase(Locale.ROOT) + "%";
            return cb.or(
                    cb.like(cb.lower(root.get("fullName")), like),
                    cb.like(cb.lower(root.get("clientCode")), like),
                    cb.like(root.get("phone"), like));
        };
    }

    /** Clientes con al menos un préstamo asignado al cobrador. */
    public static Specification<Client> clientInPortfolioOf(UUID collectorId) {
        return (root, query, cb) -> {
            if (collectorId == null) {
                return null;
            }
            var loans = query.subquery(Long.class);
            var loan = loans.from(Loan.class);
            loans.select(loan.get("id")).where(
                    cb.equal(loan.get("client"), root),
                    cb.equal(loan.get("collector").get("id"), collectorId));
            return cb.exists(loans);
        };
    }
}
