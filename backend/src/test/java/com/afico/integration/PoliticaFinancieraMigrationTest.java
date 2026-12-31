package com.afico.integration;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.containers.PostgreSQLContainer;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** V17 sobre una base con datos como los de hoy, y su reversa manual. */
class PoliticaFinancieraMigrationTest {

    @Test
    void v17NoCambiaLoExistenteYSuReversaDevuelveElSaldoAFavorALasCuotas() throws IOException {
        try (var postgres = new PostgreSQLContainer<>("postgres:16-alpine")) {
            postgres.start();
            var source = new DriverManagerDataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
            migrate(source, "16");

            var jdbc = new JdbcTemplate(source);
            UUID user = UUID.randomUUID();
            jdbc.update("INSERT INTO users (user_id, email, password, full_name, role) "
                    + "VALUES (?, 'a@prueba.local', 'x', 'A', 'ADMIN')", user);
            jdbc.update("INSERT INTO clients (client_code, full_name, phone, address) "
                    + "VALUES ('CLI1', 'B', '9990000000', 'Calle 1')");
            long withSchedule = loan(jdbc, "PRE1", "600", "250", "350", user);
            long withoutSchedule = loan(jdbc, "PRE2", "5500", "3000", "2500", user);
            installment(jdbc, withSchedule, 1, "300", "PAID");
            installment(jdbc, withSchedule, 2, "0", "PENDING");
            jdbc.update("UPDATE payment_schedules SET paid_amount = 250, status = 'PARTIAL' "
                    + "WHERE loan_id = ? AND payment_number = 1", withSchedule);
            List<?> loansBefore = jdbc.queryForList("SELECT id, total_amount, paid_amount, balance, status, "
                    + "next_payment_date FROM loans ORDER BY id");
            List<?> scheduleBefore = jdbc.queryForList("SELECT * FROM payment_schedules ORDER BY id");

            migrate(source, "17");

            assertThat(jdbc.queryForList("SELECT id, total_amount, paid_amount, balance, status, next_payment_date "
                    + "FROM loans ORDER BY id")).isEqualTo(loansBefore);
            assertThat(jdbc.queryForList("SELECT * FROM payment_schedules ORDER BY id")).isEqualTo(scheduleBefore);
            assertThat(opening(jdbc, withSchedule, "INTEREST")).isEqualByComparingTo("50");
            assertThat(opening(jdbc, withSchedule, "PRINCIPAL")).isEqualByComparingTo("200");
            assertThat(opening(jdbc, withoutSchedule, "BALANCE")).isEqualByComparingTo("3000");
            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM payment_schedules WHERE loan_id = ?", Integer.class,
                    withoutSchedule)).isZero();

            // Un cliente con $100 a favor antes de revertir
            jdbc.update("UPDATE loans SET advance_amount = 100, paid_amount = 350, balance = 250 WHERE id = ?",
                    withSchedule);

            jdbc.execute(Files.readString(Path.of("db/rollback/V17__reversa.sql")));

            assertThat(jdbc.queryForList("SELECT paid_amount FROM payment_schedules WHERE loan_id = ? "
                    + "ORDER BY payment_number", BigDecimal.class, withSchedule))
                    .usingElementComparator(BigDecimal::compareTo)
                    .containsExactly(new BigDecimal("300"), new BigDecimal("50"));
            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM flyway_schema_history WHERE version = '17'",
                    Integer.class)).isZero();
            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM information_schema.columns "
                    + "WHERE table_name = 'loans' AND column_name = 'advance_amount'", Integer.class)).isZero();

            migrate(source, "18"); // se puede volver a aplicar, y lo existente queda marcado como simulado
            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM loans WHERE simulated", Integer.class)).isEqualTo(2);

            jdbc.execute(Files.readString(Path.of("db/rollback/V18__reversa.sql")));
            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM information_schema.columns "
                    + "WHERE column_name = 'simulated'", Integer.class)).isZero();
            migrate(source, "18");

            // V19: lo que ya existía queda como cargo fijo, con los mismos importes y el mismo calendario
            String amounts = "SELECT id, amount, interest_rate, total_amount, payment_amount, paid_amount, balance, "
                    + "status, next_payment_date FROM loans ORDER BY id";
            List<?> before19 = jdbc.queryForList(amounts);
            List<?> schedule19 = jdbc.queryForList("SELECT * FROM payment_schedules ORDER BY id");
            migrate(source, "19");
            assertThat(jdbc.queryForList(amounts)).isEqualTo(before19);
            assertThat(jdbc.queryForList("SELECT * FROM payment_schedules ORDER BY id")).isEqualTo(schedule19);
            assertThat(jdbc.queryForList("SELECT DISTINCT interest_method FROM loans", String.class))
                    .containsExactly("FLAT");

            jdbc.execute(Files.readString(Path.of("db/rollback/V19__reversa.sql")));
            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM information_schema.columns "
                    + "WHERE column_name = 'interest_method'", Integer.class)).isZero();
            migrate(source, "19");
        }
    }

    private static long loan(JdbcTemplate jdbc, String code, String total, String paid, String balance, UUID user) {
        return jdbc.queryForObject("INSERT INTO loans (loan_code, client_id, amount, interest_rate, total_amount, "
                + "paid_amount, balance, payment_frequency, payment_amount, start_date, due_date, next_payment_date, "
                + "status, created_by) SELECT ?, id, ?, 20, ?, ?, ?, 'DAILY', 300, CURRENT_DATE - 5, "
                + "CURRENT_DATE + 5, CURRENT_DATE - 4, 'ACTIVE', ? FROM clients RETURNING id", Long.class,
                code, new BigDecimal(total), new BigDecimal(total), new BigDecimal(paid), new BigDecimal(balance), user);
    }

    private static void installment(JdbcTemplate jdbc, long loan, int number, String paid, String status) {
        jdbc.update("INSERT INTO payment_schedules (loan_id, payment_number, due_date, principal_amount, "
                + "interest_amount, expected_amount, paid_amount, status) "
                + "VALUES (?, ?, CURRENT_DATE - 5 + ?, 250, 50, 300, ?, ?)", loan, number, number,
                new BigDecimal(paid), status);
    }

    private static BigDecimal opening(JdbcTemplate jdbc, long loan, String concept) {
        return jdbc.queryForObject("SELECT SUM(amount) FROM loan_movements WHERE loan_id = ? AND kind = 'OPENING' "
                + "AND concept = ?", BigDecimal.class, loan, concept);
    }

    private static void migrate(DriverManagerDataSource source, String target) {
        Flyway.configure().dataSource(source).locations("classpath:db/migration").target(target).load().migrate();
    }
}
