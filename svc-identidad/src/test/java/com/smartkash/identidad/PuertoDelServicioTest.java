package com.smartkash.identidad;

import org.junit.jupiter.api.Test;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.env.MutablePropertySources;
import org.springframework.core.env.PropertySource;
import org.springframework.core.env.PropertySourcesPropertyResolver;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Comprueba en qué puerto escucha el servicio cuando nadie lo cambia.
 *
 * <p>Por qué importa: cada servicio tiene un puerto propio para poder arrancarlos todos a la vez
 * en el mismo equipo. El 8080 queda reservado para el gateway, la puerta de entrada única de la
 * API; identidad usa el 8081. Si el servicio no declarara su puerto, Spring Boot le daría el
 * 8080 por defecto y chocaría con el gateway.</p>
 *
 * <p>Cómo se comprueba: se lee el archivo {@code application.yml} real del servicio y se
 * resuelve {@code server.port} sin ninguna variable de entorno. Así se ve el valor por defecto
 * escrito en el archivo, aunque en el equipo donde corre la prueba alguien haya definido
 * {@code IDENTIDAD_PUERTO}. No arranca el servicio ni necesita Docker.</p>
 */
class PuertoDelServicioTest {

    /** Puerto que el análisis de arquitectura asigna al servicio de identidad. */
    private static final int PUERTO_DE_IDENTIDAD = 8081;

    /** Sin variable de entorno, el servicio escucha en su puerto propio y no en el 8080. */
    @Test
    void sin_variable_de_entorno_escucha_en_el_8081() throws IOException {
        List<PropertySource<?>> fuentes = new YamlPropertySourceLoader()
                .load("application", new ClassPathResource("application.yml"));

        MutablePropertySources soloElArchivo = new MutablePropertySources();
        fuentes.forEach(soloElArchivo::addLast);

        Integer puerto = new PropertySourcesPropertyResolver(soloElArchivo)
                .getProperty("server.port", Integer.class);

        assertThat(puerto).isEqualTo(PUERTO_DE_IDENTIDAD);
    }
}
