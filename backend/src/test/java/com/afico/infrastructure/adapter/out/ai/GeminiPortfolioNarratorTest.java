package com.afico.infrastructure.adapter.out.ai;

import com.afico.domain.exception.ServiceUnavailableException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.auth.oauth2.AccessToken;
import com.google.auth.oauth2.GoogleCredentials;
import com.google.genai.Client;
import com.google.genai.types.HttpOptions;
import com.google.genai.types.HttpRetryOptions;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Usa el SDK real contra un servidor local: no sale a internet ni genera costo. */
class GeminiPortfolioNarratorTest {

    private final ObjectMapper json = new ObjectMapper();
    private HttpServer server;
    private Client client;
    private GeminiPortfolioNarrator narrator;
    private int status = 200;
    private String reply;
    private JsonNode request;
    private String path;

    @BeforeEach
    void start() throws Exception {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/", exchange -> {
            path = exchange.getRequestURI().getPath();
            request = json.readTree(exchange.getRequestBody());
            byte[] body = reply.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("content-type", "application/json");
            exchange.sendResponseHeaders(status, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
        client = Client.builder().vertexAI(true).project("proyecto").location("global")
                .credentials(GoogleCredentials.create(new AccessToken("prueba", new Date(Long.MAX_VALUE))))
                .httpOptions(HttpOptions.builder().baseUrl("http://127.0.0.1:" + server.getAddress().getPort())
                        .retryOptions(HttpRetryOptions.builder().attempts(1)).build())
                .build();
        narrator = new GeminiPortfolioNarrator(client, "gemini-3.8-flash");
    }

    @AfterEach
    void stop() {
        client.close();
        server.stop(0);
    }

    @Test
    void sinProyectoQuedaApagado() {
        assertThat(new GeminiPortfolioNarrator("", "global", "gemini-3.8-flash").isConfigured()).isFalse();
        assertThat(narrator.isConfigured()).isTrue();
    }

    @Test
    void pideLaSalidaConEsquemaYLaLee() throws Exception {
        reply = message("STOP", json.writeValueAsString(Map.of(
                "headline", "Titular", "findings", List.of("Uno", "Dos"), "actions", List.of("Tres"))));

        var narrative = narrator.describe("Préstamos activos: 10");

        assertThat(narrative.headline()).isEqualTo("Titular");
        assertThat(narrative.findings()).containsExactly("Uno", "Dos");
        assertThat(narrative.actions()).containsExactly("Tres");
        assertThat(path).contains("/projects/proyecto/locations/global/publishers/google/models/gemini-3.8-flash");
        assertThat(request.at("/generationConfig/responseSchema/required")).hasSize(3);
        assertThat(request.at("/systemInstruction").toString()).contains("analista de cobranza");
        assertThat(request.at("/contents").toString()).contains("Préstamos activos: 10");
    }

    @ParameterizedTest
    @ValueSource(strings = {"SAFETY", "MAX_TOKENS", "RECITATION"})
    void noUsaUnaRespuestaIncompleta(String finishReason) throws Exception {
        reply = message(finishReason, "{\"headline\":\"Tit");

        assertThatThrownBy(() -> narrator.describe("x")).isInstanceOf(ServiceUnavailableException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {"esto no es json", "{\"headline\":\"Titular\"}"})
    void unaSalidaMalFormadaNoRompeLaAplicacion(String text) throws Exception {
        reply = message("STOP", text);

        assertThatThrownBy(() -> narrator.describe("x")).isInstanceOf(ServiceUnavailableException.class);
    }

    @Test
    void siGoogleBloqueaLaSolicitudAvisa() {
        reply = "{\"promptFeedback\":{\"blockReason\":\"SAFETY\"}}";

        assertThatThrownBy(() -> narrator.describe("x")).isInstanceOf(ServiceUnavailableException.class);
    }

    @ParameterizedTest
    @ValueSource(ints = {401, 429, 503})
    void losErroresDeLaApiNoSeExponen(int code) {
        status = code;
        reply = "{\"error\":{\"code\":" + code + ",\"message\":\"detalle interno\",\"status\":\"X\"}}";

        assertThatThrownBy(() -> narrator.describe("x")).isInstanceOf(ServiceUnavailableException.class)
                .hasMessageNotContaining("detalle interno");
    }

    private String message(String finishReason, String text) throws Exception {
        return json.writeValueAsString(Map.of("candidates", List.of(Map.of("finishReason", finishReason,
                "content", Map.of("role", "model", "parts", List.of(Map.of("text", text))))),
                "usageMetadata", Map.of("totalTokenCount", 30)));
    }
}
