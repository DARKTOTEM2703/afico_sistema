package com.afico.infrastructure.adapter.out.ai;

import com.afico.domain.exception.ServiceUnavailableException;
import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Usa el SDK real contra un servidor local: no sale a internet ni genera costo. */
class ClaudePortfolioNarratorTest {

    private final ObjectMapper json = new ObjectMapper();
    private HttpServer server;
    private ClaudePortfolioNarrator narrator;
    private int status = 200;
    private String reply;
    private JsonNode request;
    private String beta;

    @BeforeEach
    void start() throws Exception {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/v1/messages", exchange -> {
            request = json.readTree(exchange.getRequestBody());
            beta = exchange.getRequestHeaders().getFirst("anthropic-beta");
            byte[] body = reply.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("content-type", "application/json");
            exchange.sendResponseHeaders(status, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
        narrator = new ClaudePortfolioNarrator(AnthropicOkHttpClient.builder().apiKey("prueba").maxRetries(0)
                .baseUrl("http://127.0.0.1:" + server.getAddress().getPort()).build(), "claude-opus-5-6");
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    @Test
    void sinClaveQuedaApagado() {
        assertThat(new ClaudePortfolioNarrator("", "claude-opus-5-6").isConfigured()).isFalse();
        assertThat(narrator.isConfigured()).isTrue();
    }

    @Test
    void pideLaSalidaConEsquemaYLaLee() throws Exception {
        reply = message("end_turn", json.writeValueAsString(Map.of(
                "headline", "Titular", "findings", List.of("Uno", "Dos"), "actions", List.of("Tres"))));

        var narrative = narrator.describe("Préstamos activos: 10");

        assertThat(narrative.headline()).isEqualTo("Titular");
        assertThat(narrative.findings()).containsExactly("Uno", "Dos");
        assertThat(narrative.actions()).containsExactly("Tres");
        assertThat(request.path("model").asText()).isEqualTo("claude-opus-5-6");
        assertThat(request.path("fallbacks").asText()).isEqualTo("default");
        assertThat(beta).contains("server-side-fallback-2026-07-01");
        assertThat(request.at("/output_config/effort").asText()).isEqualTo("medium");
        assertThat(request.at("/output_config/format/schema/required")).hasSize(3);
        assertThat(request.at("/messages/0/content").toString()).contains("Préstamos activos: 10");
    }

    @ParameterizedTest
    @ValueSource(strings = {"refusal", "max_tokens", "schema_enforcement_failed"})
    void noUsaUnaRespuestaIncompleta(String stopReason) throws Exception {
        reply = message(stopReason, "{\"headline\":\"Tit");

        assertThatThrownBy(() -> narrator.describe("x")).isInstanceOf(ServiceUnavailableException.class);
    }

    @ParameterizedTest
    @ValueSource(ints = {401, 429, 529})
    void losErroresDeLaApiNoSeExponen(int code) {
        status = code;
        reply = "{\"type\":\"error\",\"error\":{\"type\":\"api_error\",\"message\":\"detalle interno\"}}";

        assertThatThrownBy(() -> narrator.describe("x")).isInstanceOf(ServiceUnavailableException.class)
                .hasMessageNotContaining("detalle interno");
    }

    @Test
    void jsonInvalidoNoRompeLaAplicacion() throws Exception {
        reply = message("end_turn", "esto no es json");

        assertThatThrownBy(() -> narrator.describe("x")).isInstanceOf(ServiceUnavailableException.class);
    }

    private String message(String stopReason, String text) throws Exception {
        return json.writeValueAsString(Map.of("id", "msg_prueba", "type", "message", "role", "assistant",
                "model", "claude-opus-5-6", "content", List.of(Map.of("type", "text", "text", text)),
                "stop_reason", stopReason, "usage", Map.of("input_tokens", 10, "output_tokens", 20)));
    }
}
