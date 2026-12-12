package com.smartkash.eureka;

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
 * Comprueba que el servidor de descubrimiento lee por sí mismo el archivo {@code .env} del desarrollo local.
 *
 * <p>Por qué importa: así se arranca igual en Windows, Linux o macOS con Maven o con Java, sin
 * cargar antes las variables a mano ni depender de scripts de un sistema operativo.</p>
 *
 * <p>Cómo se comprueba: se lee el {@code application.yml} real y se mira qué archivo importa. No
 * arranca la aplicación, no necesita Docker ni toca el {@code .env} de tu equipo.</p>
 */
class ArchivoEnvLocalTest {

    /**
     * El archivo se busca en dos sitios, porque la carpeta de ejecución cambia:
     * {@code spring-boot:run} ejecuta dentro del módulo (el archivo está en la carpeta de arriba)
     * y {@code java -jar}, en la raíz. {@code optional:} permite arrancar sin él (pruebas,
     * producción) y {@code [.properties]} indica su formato, NOMBRE=valor, porque Spring no
     * reconoce la extensión {@code .env}.
     */
    @Test
    void application_yml_importa_el_env_como_archivo_opcional() throws IOException {
        List<PropertySource<?>> fuentes = new YamlPropertySourceLoader()
                .load("application", new ClassPathResource("application.yml"));
        MutablePropertySources soloElArchivo = new MutablePropertySources();
        fuentes.forEach(soloElArchivo::addLast);

        var valores = new PropertySourcesPropertyResolver(soloElArchivo);

        assertThat(valores.getProperty("spring.config.import[0]"))
                .isEqualTo("optional:file:../.env[.properties]");
        assertThat(valores.getProperty("spring.config.import[1]"))
                .isEqualTo("optional:file:.env[.properties]");
    }
}
