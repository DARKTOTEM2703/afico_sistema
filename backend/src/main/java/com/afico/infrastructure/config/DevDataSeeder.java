package com.afico.infrastructure.config;

import com.afico.application.dto.CollectorPayment;
import com.afico.application.dto.LoanConditions;
import com.afico.application.port.in.CreateLoanUseCase;
import com.afico.application.port.in.ProcessPaymentUseCase;
import com.afico.domain.model.User;
import com.afico.domain.model.User.UserRole;
import com.afico.infrastructure.adapter.out.persistence.entity.Client;
import com.afico.infrastructure.adapter.out.persistence.repository.ClientRepository;
import com.afico.infrastructure.adapter.out.persistence.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

/**
 * Cuentas y cartera de prueba. Solo existe con el perfil dev y si DEV_ACCOUNTS_PASSWORD está definida,
 * así ninguna contraseña conocida puede llegar a producción. Usa los casos de uso reales.
 */
@Slf4j
@Component
@Profile("dev")
@Order(100)
@RequiredArgsConstructor
public class DevDataSeeder implements CommandLineRunner {

    private static final String DOMAIN = "@demo.afico.local";

    private final UserRepository users;
    private final ClientRepository clients;
    private final CreateLoanUseCase createLoan;
    private final ProcessPaymentUseCase processPayment;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;

    @Value("${afico.dev.accounts-password:}")
    private String password;

    @Override
    public void run(String... args) {
        if (password.isBlank()) {
            log.info("DEV_ACCOUNTS_PASSWORD no está definida: no se crean cuentas de prueba");
            return;
        }
        if (users.existsByEmail("admin" + DOMAIN)) {
            return;
        }
        account("admin", "Admin Demo", UserRole.ADMIN);
        account("gerente", "Gerente Demo", UserRole.GERENTE);
        account("operador", "Operador Demo", UserRole.OPERADOR);
        User norte = account("cobrador1", "Cobrador Norte Demo", UserRole.COBRADOR);
        User sur = account("cobrador2", "Cobrador Sur Demo", UserRole.COBRADOR);

        LocalDate today = LocalDate.now(clock);
        // Un caso de cada color del semáforo por cobrador
        int[] startedDaysAgo = {0, 5, 20};
        List<Client> demo = clients.findByStatus("ACTIVE");
        for (int i = 0; i < Math.min(6, demo.size()); i++) {
            User collector = i % 2 == 0 ? norte : sur;
            var loan = createLoan.createLoan(demo.get(i).getId(), LoanConditions.of(BigDecimal.valueOf(2000 + 500L * i),
                    BigDecimal.valueOf(20), "DAILY", "FLAT", 26, null), today.minusDays(startedDaysAgo[i / 2]),
                    collector.getId());
            if (i / 2 > 0) {
                processPayment.registerCollectorPayment(new CollectorPayment(loan.getId(), loan.getInstallmentAmount(),
                        "EFECTIVO", collector.getId(), true, null, null, null, null, "Pago de prueba"));
            }
        }
        log.info("Cuentas de prueba creadas: admin, gerente, operador, cobrador1 y cobrador2 en {}", DOMAIN);
    }

    private User account(String name, String fullName, UserRole role) {
        return users.save(new User(name + DOMAIN, passwordEncoder.encode(password), fullName, role));
    }
}
