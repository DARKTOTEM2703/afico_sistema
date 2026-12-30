package com.afico.integration;

import com.afico.infrastructure.security.TokenHash;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.containers.PostgreSQLContainer;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** V16 sobre una base que ya tiene tokens en claro. */
class TokenHashMigrationTest {

    @Test
    void losTokensExistentesQuedanConElMismoHashQueCalculaLaAplicacion() {
        try (var postgres = new PostgreSQLContainer<>("postgres:16-alpine")) {
            postgres.start();
            var source = new DriverManagerDataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
            migrate(source, "15");

            var jdbc = new JdbcTemplate(source);
            UUID user = UUID.randomUUID();
            String session = UUID.randomUUID().toString();
            String reset = UUID.randomUUID().toString();
            UUID portal = UUID.randomUUID();
            jdbc.update("INSERT INTO users (user_id, email, password, full_name, role, magic_link_token) "
                    + "VALUES (?, 'a@prueba.local', 'x', 'A', 'ADMIN', ?)", user, reset);
            jdbc.update("INSERT INTO refresh_tokens (token, user_id, expires_at) VALUES (?, ?, now())", session, user);
            jdbc.update("INSERT INTO clients (client_code, full_name, phone, address, magic_link_token) "
                    + "VALUES ('CLI1', 'B', '9990000000', 'Calle 1', ?)", portal);

            migrate(source, "16");

            assertThat(jdbc.queryForObject("SELECT token FROM refresh_tokens", String.class))
                    .isEqualTo(TokenHash.of(session));
            assertThat(jdbc.queryForObject("SELECT magic_link_token FROM users WHERE user_id = ?", String.class, user))
                    .isEqualTo(TokenHash.of(reset));
            assertThat(jdbc.queryForObject("SELECT magic_link_token FROM clients WHERE client_code = 'CLI1'",
                    String.class)).isEqualTo(TokenHash.of(portal.toString()));
        }
    }

    private static void migrate(DriverManagerDataSource source, String target) {
        Flyway.configure().dataSource(source).locations("classpath:db/migration").target(target).load().migrate();
    }
}
