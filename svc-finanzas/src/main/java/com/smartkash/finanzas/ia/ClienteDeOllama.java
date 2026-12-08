package com.smartkash.finanzas.ia;

import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.ollama.OllamaChatModel;
import org.springframework.ai.ollama.api.OllamaApi;
import org.springframework.ai.ollama.api.OllamaChatOptions;
import org.springframework.core.retry.RetryPolicy;
import org.springframework.core.retry.RetryTemplate;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Objects;

/**
 * Crea el cliente de chat de Spring AI que habla con Ollama por HTTP. Lo usan los adaptadores de
 * IA de sugerencias y del asistente; el dominio y los casos de uso no lo conocen.
 *
 * <p>Reglas: temperatura baja ({@value #TEMPERATURA}) para respuestas estables; sin reintentos,
 * porque el caso de uso ya tiene su plan B (sin sugerencia o plantilla); la conexión se abandona
 * a los {@value #SEGUNDOS_PARA_CONECTAR} segundos y la lectura al tiempo máximo. Crear el cliente
 * no conecta con Ollama: el servicio arranca aunque Ollama esté apagado.</p>
 */
public final class ClienteDeOllama {

    /** Temperatura del modelo: cerca de cero, el modelo elige casi siempre la palabra más probable. */
    public static final double TEMPERATURA = 0.1;

    private static final long SEGUNDOS_PARA_CONECTAR = 2;

    private ClienteDeOllama() {
    }

    /**
     * Crea el cliente.
     *
     * @param url          dirección base de Ollama, por ejemplo {@code http://localhost:11434}
     * @param modelo       nombre del modelo descargado en Ollama, por ejemplo {@code qwen2.5:3b}
     * @param tiempoMaximo espera máxima por una respuesta
     * @return el cliente, listo para llamar
     */
    public static ChatModel crear(String url, String modelo, Duration tiempoMaximo) {
        Objects.requireNonNull(url, "Falta smartkash.ia.ollama.url");
        Objects.requireNonNull(modelo, "Falta smartkash.ia.ollama.modelo");
        Duration paraConectar = Duration.ofSeconds(SEGUNDOS_PARA_CONECTAR);
        HttpClient http = HttpClient.newBuilder()
                .connectTimeout(tiempoMaximo.compareTo(paraConectar) < 0 ? tiempoMaximo : paraConectar)
                .build();
        JdkClientHttpRequestFactory fabrica = new JdkClientHttpRequestFactory(http);
        fabrica.setReadTimeout(tiempoMaximo);

        OllamaApi api = OllamaApi.builder()
                .baseUrl(url)
                .restClientBuilder(RestClient.builder().requestFactory(fabrica))
                .build();
        return OllamaChatModel.builder()
                .ollamaApi(api)
                .options(OllamaChatOptions.builder().model(modelo).temperature(TEMPERATURA).build())
                .retryTemplate(new RetryTemplate(RetryPolicy.withMaxRetries(0)))
                .build();
    }
}
