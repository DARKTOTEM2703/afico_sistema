package com.afico.infrastructure.adapter.out.ai;

import com.afico.application.port.out.PortfolioNarratorPort;
import com.afico.domain.exception.ServiceUnavailableException;
import com.anthropic.client.AnthropicClient;
import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import com.anthropic.errors.AnthropicException;
import com.anthropic.models.beta.AnthropicBeta;
import com.anthropic.models.beta.messages.BetaOutputConfig;
import com.anthropic.models.beta.messages.BetaStopReason;
import com.anthropic.models.beta.messages.MessageCreateParams;
import com.anthropic.models.beta.messages.StructuredMessage;
import com.anthropic.models.beta.messages.StructuredMessageCreateParams;
import com.fasterxml.jackson.annotation.JsonPropertyDescription;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;

/** Único punto que conoce el SDK de Claude. Sin clave configurada queda apagado y no hace llamadas. */
@Slf4j
@Component
public class ClaudePortfolioNarrator implements PortfolioNarratorPort {

    /** Incluye el razonamiento del modelo; es también el tope de gasto por resumen. */
    private static final long MAX_TOKENS = 8_000;
    private static final Duration TIMEOUT = Duration.ofSeconds(60);
    private static final String UNAVAILABLE = "No fue posible generar el resumen. Intente de nuevo en unos minutos.";

    private static final String INSTRUCTIONS = """
            Eres analista de cobranza en una financiera mexicana de préstamos personales. Recibes indicadores \
            agregados de su cartera, ya calculados. Escribe para la gerencia, en español de México, con frases \
            cortas y sin tecnicismos.

            - Usa solo las cifras recibidas y cópialas tal como aparecen. No calcules, redondees ni estimes otras.
            - No atribuyas causas que los datos no muestran. Si algo debe investigarse, ponlo como acción.
            - No compares con promedios del sector ni con metas: no los tienes.
            - Las acciones deben ser cosas que la oficina o los cobradores puedan hacer esta semana, con trato \
            respetuoso al cliente y sin contactar a terceros.
            """;

    private final AnthropicClient client;
    private final String model;

    @Autowired
    public ClaudePortfolioNarrator(@Value("${app.ai.anthropic-api-key:}") String apiKey,
                                   @Value("${app.ai.model}") String model) {
        this(apiKey.isBlank() ? null
                : AnthropicOkHttpClient.builder().apiKey(apiKey).timeout(TIMEOUT).maxRetries(1).build(), model);
    }

    ClaudePortfolioNarrator(AnthropicClient client, String model) {
        this.client = client;
        this.model = model;
    }

    @Override
    public boolean isConfigured() {
        return client != null;
    }

    @Override
    public Narrative describe(String figures) {
        StructuredMessageCreateParams<Output> request = MessageCreateParams.builder()
                .model(model)
                .maxTokens(MAX_TOKENS)
                .system(INSTRUCTIONS)
                // Si el modelo declina la solicitud, la API la reintenta con otro modelo de Claude
                .fallbacksDefault()
                .addBeta(AnthropicBeta.SERVER_SIDE_FALLBACK_2026_07_01)
                .outputConfig(Output.class, BetaOutputConfig.Effort.MEDIUM)
                .addUserMessage(figures)
                .build();
        try {
            StructuredMessage<Output> response = client.beta().messages().create(request);
            BetaStopReason stop = response.stopReason().orElse(null);
            log.info("Resumen de cartera: modelo={} entrada={} salida={} fin={}", response.model().asString(),
                    response.usage().inputTokens(), response.usage().outputTokens(), stop);
            // Cualquier otro final (rechazo, corte por longitud, esquema no cumplido) deja una salida inservible
            if (!BetaStopReason.END_TURN.equals(stop)) {
                throw new ServiceUnavailableException(UNAVAILABLE, null);
            }
            Output output = response.content().stream()
                    .flatMap(block -> block.text().stream())
                    .reduce((earlier, last) -> last)
                    .orElseThrow(() -> new ServiceUnavailableException(UNAVAILABLE, null))
                    .text();
            return new Narrative(output.headline(), output.findings(), output.actions());
        } catch (AnthropicException e) {
            log.error("Claude no generó el resumen de cartera", e);
            throw new ServiceUnavailableException(UNAVAILABLE, e);
        }
    }

    record Output(
            @JsonPropertyDescription("Una frase con lo más importante del estado de la cartera") String headline,
            @JsonPropertyDescription("De dos a cuatro hallazgos, una frase cada uno") List<String> findings,
            @JsonPropertyDescription("De dos a tres acciones concretas, una frase cada una") List<String> actions) {
    }
}
