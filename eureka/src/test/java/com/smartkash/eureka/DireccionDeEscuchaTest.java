package com.smartkash.eureka;

import org.junit.jupiter.api.Test;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.MutablePropertySources;
import org.springframework.core.env.PropertySource;
import org.springframework.core.env.PropertySourcesPropertyResolver;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Comprueba en qué dirección escucha el servidor de descubrimiento.
 *
 * <p>Por qué importa: arrancado directamente en un equipo solo debe atender a ese equipo
 * (127.0.0.1), para que nadie de la red llegue al registro de servicios. Dentro de un contenedor
 * esa dirección es la del propio contenedor y los demás no llegarían a él, así que hay que poder
 * cambiarla con una variable.</p>
 *
 * <p>Cómo se comprueba: se lee el {@code application.yml} real y se resuelve
 * {@code server.address} con y sin la variable. No arranca el servidor.</p>
 */
class DireccionDeEscuchaTest {

    /** Sin la variable se mantiene el valor seguro: solo el propio equipo. */
    @Test
    void por_defecto_escucha_solo_en_el_propio_equipo() throws IOException {
        assertThat(direccionCon(Map.of())).isEqualTo("127.0.0.1");
    }

    /** Con la variable (la pone compose.yaml) escucha donde se le indique. */
    @Test
    void la_variable_cambia_la_direccion() throws IOException {
        assertThat(direccionCon(Map.of("EUREKA_DIRECCION_ESCUCHA", "0.0.0.0"))).isEqualTo("0.0.0.0");
    }

    /**
     * Resuelve la dirección de escucha del application.yml.
     *
     * @param variables variables de entorno simuladas
     * @return la dirección resultante
     * @throws IOException si no se puede leer el archivo
     */
    private static String direccionCon(Map<String, Object> variables) throws IOException {
        MutablePropertySources fuentes = new MutablePropertySources();
        fuentes.addLast(new MapPropertySource("variables", variables));
        List<PropertySource<?>> archivo = new YamlPropertySourceLoader()
                .load("application", new ClassPathResource("application.yml"));
        archivo.forEach(fuentes::addLast);
        return new PropertySourcesPropertyResolver(fuentes).getProperty("server.address");
    }
}
