package com.smartkash.asistente.ia;

import org.springframework.ai.chat.model.ChatModel;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;

/**
 * Crea el cliente de Ollama solo cuando {@code smartkash.ia.proveedor} vale {@code ollama}. Con el
 * proveedor simulado, que es el valor por defecto, este bean no existe y ningún dato sale del
 * servicio.
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(prefix = "smartkash.ia", name = "proveedor", havingValue = "ollama")
class ConfiguracionDeOllama {

    @Bean
    ChatModel modeloDeOllama(@Value("${smartkash.ia.ollama.url}") String url,
                             @Value("${smartkash.ia.ollama.modelo}") String modelo,
                             @Value("${smartkash.ia.tiempo-maximo}") Duration tiempoMaximo) {
        return ClienteDeOllama.crear(url, modelo, tiempoMaximo);
    }
}
