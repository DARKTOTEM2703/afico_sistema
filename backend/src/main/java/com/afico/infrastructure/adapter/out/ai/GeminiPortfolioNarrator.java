package com.afico.infrastructure.adapter.out.ai;

import com.afico.application.port.out.PortfolioNarratorPort;
import com.afico.domain.exception.ServiceUnavailableException;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectReader;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.google.auth.oauth2.GoogleCredentials;
import com.google.genai.Client;
import com.google.genai.errors.ApiException;
import com.google.genai.errors.GenAiIOException;
import com.google.genai.types.Content;
import com.google.genai.types.FinishReason;
import com.google.genai.types.GenerateContentConfig;
import com.google.genai.types.GenerateContentResponse;
import com.google.genai.types.HttpOptions;
import com.google.genai.types.HttpRetryOptions;
import com.google.genai.types.Part;
import com.google.genai.types.Schema;
import com.google.genai.types.Type;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.List;
import java.util.Map;

/**
 * Único punto que conoce el SDK de Gemini. Lo usa por Agent Platform (antes Vertex AI) con la identidad de Google del
 * servicio, sin llaves. Sin proyecto configurado queda apagado y no hace llamadas.
 */
@Slf4j
@Component
public class GeminiPortfolioNarrator implements PortfolioNarratorPort {

    /** Incluye el razonamiento del modelo; es también el tope de gasto por resumen. */
    private static final int MAX_TOKENS = 8_000;
    private static final int TIMEOUT_MS = 60_000;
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

    private static final ObjectReader OUTPUT = JsonMapper.builder()
            .enable(DeserializationFeature.FAIL_ON_NULL_CREATOR_PROPERTIES)
            .enable(DeserializationFeature.FAIL_ON_MISSING_CREATOR_PROPERTIES)
            .build().readerFor(Narrative.class);

    private static final GenerateContentConfig CONFIG = GenerateContentConfig.builder()
            .systemInstruction(Content.fromParts(Part.fromText(INSTRUCTIONS)))
            .maxOutputTokens(MAX_TOKENS)
            .responseMimeType("application/json")
            .responseSchema(Schema.builder().type(Type.Known.OBJECT)
                    .properties(Map.of(
                            "headline", Schema.builder().type(Type.Known.STRING)
                                    .description("Una frase con lo más importante del estado de la cartera").build(),
                            "findings", sentences("De dos a cuatro hallazgos, una frase cada uno"),
                            "actions", sentences("De dos a tres acciones concretas, una frase cada una")))
                    .required("headline", "findings", "actions")
                    .propertyOrdering("headline", "findings", "actions"))
            .build();

    private final Client client;
    private final String model;

    @Autowired
    public GeminiPortfolioNarrator(@Value("${app.ai.google-project:}") String project,
                                   @Value("${app.ai.google-region:global}") String region,
                                   @Value("${app.ai.model}") String model) {
        this(project.isBlank() ? null : connect(project, region), model);
    }

    GeminiPortfolioNarrator(Client client, String model) {
        this.client = client;
        this.model = model;
    }

    private static Client connect(String project, String region) {
        try {
            return Client.builder().vertexAI(true).project(project).location(region)
                    .credentials(GoogleCredentials.getApplicationDefault()
                            .createScoped("https://www.googleapis.com/auth/cloud-platform"))
                    .httpOptions(HttpOptions.builder().timeout(TIMEOUT_MS)
                            .retryOptions(HttpRetryOptions.builder().attempts(2)).build())
                    .build();
        } catch (IOException e) {
            // El resumen es opcional: sin credenciales de Google la aplicación arranca igual
            log.error("Resumen con IA apagado: no hay credenciales de Google ({})", e.getMessage());
            return null;
        }
    }

    private static Schema sentences(String description) {
        return Schema.builder().type(Type.Known.ARRAY).description(description)
                .items(Schema.builder().type(Type.Known.STRING)).build();
    }

    @Override
    public boolean isConfigured() {
        return client != null;
    }

    @Override
    public Narrative describe(String figures) {
        try {
            GenerateContentResponse response = client.models.generateContent(model, figures, CONFIG);
            boolean complete = response.candidates().filter(candidates -> !candidates.isEmpty()).isPresent()
                    && response.finishReason().knownEnum() == FinishReason.Known.STOP;
            log.info("Resumen de cartera: modelo={} completo={} tokens={}", response.modelVersion().orElse(model), complete,
                    response.usageMetadata().flatMap(usage -> usage.totalTokenCount()).orElse(0));
            // Bloqueo de seguridad o corte por longitud: la salida no sirve
            if (!complete || response.text() == null) {
                throw new ServiceUnavailableException(UNAVAILABLE, null);
            }
            return OUTPUT.readValue(response.text());
        } catch (ApiException | GenAiIOException | JsonProcessingException e) {
            log.error("Gemini no generó el resumen de cartera", e);
            throw new ServiceUnavailableException(UNAVAILABLE, e);
        }
    }
}
