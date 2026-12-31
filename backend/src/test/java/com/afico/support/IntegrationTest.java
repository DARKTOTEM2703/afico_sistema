package com.afico.support;

import com.afico.application.port.out.PaymentGatewayPort;
import com.afico.domain.model.User;
import com.afico.infrastructure.adapter.out.persistence.entity.Client;
import com.afico.infrastructure.adapter.out.persistence.repository.ClientRepository;
import com.afico.infrastructure.adapter.out.persistence.repository.UserRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.HttpMethod;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.TimeZone;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

/** Aplicación completa sobre PostgreSQL real con todas las migraciones. Solo se simula la pasarela de pagos. */
@SpringBootTest
@AutoConfigureMockMvc
public abstract class IntegrationTest {

    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    protected static final String WEBHOOK_SECRET = UUID.randomUUID().toString();
    protected static final String PASSWORD = UUID.randomUUID().toString();

    static {
        TimeZone.setDefault(TimeZone.getTimeZone("America/Merida"));
        POSTGRES.start();
    }

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        String jwtSecret = (UUID.randomUUID() + "" + UUID.randomUUID() + UUID.randomUUID()).replace("-", "");
        registry.add("app.jwt.secret", () -> jwtSecret);
        registry.add("afico.seed.enabled", () -> "false");
        registry.add("app.minio.access-key", () -> UUID.randomUUID().toString());
        registry.add("app.minio.secret-key", () -> UUID.randomUUID().toString());
        registry.add("mercadopago.webhook.secret-key", () -> WEBHOOK_SECRET);
        registry.add("app.security.rate-limit.requests-per-minute", () -> "100000");
        registry.add("app.security.password-recovery.min-response-ms", () -> "0");
        registry.add("app.ai.google-project", () -> ""); // aunque la máquina lo tenga: sin llamadas con costo
    }

    @Autowired protected MockMvc mvc;
    @Autowired protected ObjectMapper json;
    @Autowired protected UserRepository users;
    @Autowired protected ClientRepository clients;
    @Autowired protected PasswordEncoder passwordEncoder;
    @MockitoBean protected PaymentGatewayPort gateway;

    /** Usuario con sesión iniciada mediante el login real. */
    protected record Session(User user, String token, String refreshToken) {
    }

    protected Session login(User.UserRole role) {
        User user = users.save(new User(role.name().toLowerCase() + "-" + UUID.randomUUID() + "@prueba.local",
                passwordEncoder.encode(PASSWORD), "Usuario " + role, role));
        Response response = call(HttpMethod.POST, "/api/v1/auth/login", null,
                Map.of("email", user.getEmail(), "password", PASSWORD));
        assertThat(response.status()).isEqualTo(200);
        return new Session(user, response.body().path("token").asText(), response.body().path("refreshToken").asText());
    }

    protected Client client() {
        Client client = new Client();
        client.setClientCode("CLI" + clients.nextClientNumber());
        client.setFullName("Cliente de Prueba");
        client.setPhone("999" + ThreadLocalRandom.current().nextLong(1_000_000, 9_999_999));
        client.setAddress("Calle 60, Centro, Mérida");
        client.setLatitude(new BigDecimal("20.9674000"));
        client.setLongitude(new BigDecimal("-89.6237000"));
        return clients.saveAndFlush(client);
    }

    protected Map<String, Object> loanRequest(Client client, User collector) {
        Map<String, Object> request = new HashMap<>(Map.of(
                "clientId", client.getId().toString(), "principalAmount", 1000, "interestRate", 20,
                "frequency", "DAILY", "numberOfInstallments", 7, "startDate", LocalDate.now().toString()));
        request.put("interestMethod", "FLAT"); // estas pruebas esperan cargo fijo: 1,000 + 20 % = 1,200
        if (collector != null) {
            request.put("collectorId", collector.getId());
        }
        return request;
    }

    protected long createLoan(Session office, Client client, User collector) {
        Response response = call(HttpMethod.POST, "/api/v1/loans", office.token(), loanRequest(client, collector));
        assertThat(response.status()).as(response.body().toString()).isEqualTo(201);
        return response.body().path("id").asLong();
    }

    protected Response pay(Session session, long loanId, String amount, UUID transactionId) {
        return call(HttpMethod.POST, "/api/v1/payments", session.token(),
                Map.of("loanId", loanId, "amount", new BigDecimal(amount), "temporaryId", transactionId));
    }

    protected BigDecimal balance(Session office, long loanId) {
        return call(HttpMethod.GET, "/api/v1/loans/" + loanId, office.token(), null).body().path("balance").decimalValue();
    }

    protected Response call(HttpMethod method, String url, String token, Object body, String... headers) {
        try {
            var request = request(method, java.net.URI.create(url)).contentType("application/json");
            if (token != null) {
                request.header("Authorization", "Bearer " + token);
            }
            for (int i = 0; i < headers.length; i += 2) {
                request.header(headers[i], headers[i + 1]);
            }
            if (body != null) {
                request.content(json.writeValueAsString(body));
            }
            MockHttpServletResponse response = mvc.perform(request).andReturn().getResponse();
            String text = response.getContentAsString(StandardCharsets.UTF_8);
            boolean isJson = response.getContentType() != null && response.getContentType().contains("json");
            return new Response(response.getStatus(), isJson && !text.isBlank() ? json.readTree(text)
                    : json.createObjectNode(), response);
        } catch (Exception e) {
            throw new IllegalStateException(method + " " + url, e);
        }
    }

    protected record Response(int status, JsonNode body, MockHttpServletResponse raw) {
    }
}
