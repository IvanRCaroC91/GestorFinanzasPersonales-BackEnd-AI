package com.smartkash.asistente;

import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.env.MapPropertySource;

import java.util.Map;

/**
 * Entrega a las pruebas la configuración que en la realidad llega por variables de entorno.
 *
 * <p>Se registra en {@code META-INF/spring.factories} de las pruebas. Desactiva el cliente de
 * Eureka y usa direcciones del dominio reservado {@code .invalid}, que no existe en internet.</p>
 */
public class EntornoDePruebas
        implements ApplicationContextInitializer<ConfigurableApplicationContext> {

    /**
     * Añade la configuración de pruebas por delante de cualquier otra fuente.
     *
     * @param contexto el contexto que Spring está preparando
     */
    @Override
    public void initialize(ConfigurableApplicationContext contexto) {
        Map<String, Object> valores = Map.of(
                "eureka.client.enabled", "false",
                "ASISTENTE_JWKS_URI", "http://identidad.pruebas.invalid/.well-known/jwks.json",
                "ASISTENTE_TOKEN_EMISOR", TokensDePrueba.EMISOR,
                "ASISTENTE_FINANZAS_URL", "http://finanzas.pruebas.invalid");
        contexto.getEnvironment().getPropertySources()
                .addFirst(new MapPropertySource("entorno-de-pruebas", valores));
    }
}
