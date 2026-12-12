package com.smartkash.identidad;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.MutablePropertySources;
import org.springframework.core.env.PropertySource;
import org.springframework.core.env.PropertySourcesPropertyResolver;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Comprueba que el servicio lee por sí mismo el archivo {@code .env} del desarrollo local.
 *
 * <p>Por qué importa: el servicio toma su configuración (base de datos, correo, clave de firma)
 * de variables. Si las lee del {@code .env} sin ayuda, se arranca igual en Windows, Linux o
 * macOS con un comando de Java o de Maven, sin scripts propios de un sistema operativo.</p>
 *
 * <p>Cómo se comprueba: la primera prueba lee el {@code application.yml} real y mira que importa
 * el archivo. Las demás arrancan una aplicación de Spring mínima, sin base de datos ni web, que
 * importa un {@code .env} escrito en una carpeta temporal, y miran qué valores llegan. No
 * necesitan Docker ni tocan el {@code .env} de tu equipo.</p>
 */
class ArchivoEnvLocalTest {

    /**
     * El application.yml busca el .env en dos sitios, porque la carpeta de ejecución cambia:
     * {@code spring-boot:run} ejecuta dentro del módulo (el archivo está en la carpeta de arriba)
     * y {@code java -jar}, en la raíz. {@code optional:} permite arrancar sin el archivo (pruebas,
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

    /** Los valores del .env, incluida una ruta escrita con "/", llegan intactos al servicio. */
    @Test
    void los_valores_del_env_llegan_a_la_configuracion(@TempDir Path carpeta) throws IOException {
        Path env = carpeta.resolve(".env");
        Files.writeString(env, """
                # Comentario que se ignora
                IDENTIDAD_SMTP_HOST=127.0.0.1
                IDENTIDAD_CLAVE_FIRMA_RUTA=C:/claves/firma.pem
                """, StandardCharsets.UTF_8);

        try (ConfigurableApplicationContext contexto = arrancarImportando(env)) {
            var entorno = contexto.getEnvironment();
            assertThat(entorno.getProperty("IDENTIDAD_SMTP_HOST")).isEqualTo("127.0.0.1");
            assertThat(entorno.getProperty("IDENTIDAD_CLAVE_FIRMA_RUTA")).isEqualTo("C:/claves/firma.pem");
        }
    }

    /** Sin archivo .env (como en las pruebas o en producción) el servicio arranca igual. */
    @Test
    void sin_archivo_env_arranca_igual(@TempDir Path carpeta) {
        try (ConfigurableApplicationContext contexto = arrancarImportando(carpeta.resolve(".env"))) {
            assertThat(contexto.getEnvironment().getProperty("IDENTIDAD_SMTP_HOST")).isNull();
        }
    }

    /**
     * Explica por qué en el .env las rutas de Windows se escriben con "/": en el formato
     * .properties la barra invertida es un carácter de escape y se pierde ("\d" queda en "d").
     */
    @Test
    void una_ruta_con_barras_invertidas_llega_estropeada() throws IOException {
        Properties leidas = new Properties();
        leidas.load(new StringReader("RUTA=C:\\dev\\claves\\firma.pem"));

        assertThat(leidas.getProperty("RUTA")).isNotEqualTo("C:\\dev\\claves\\firma.pem");
    }

    /**
     * Arranca una aplicación de Spring vacía que importa el archivo indicado, de la misma forma
     * que lo hace el servicio. No carga el application.yml real (otro nombre de configuración)
     * para que la prueba dependa solo del archivo temporal.
     */
    private static ConfigurableApplicationContext arrancarImportando(Path env) {
        String importacion = "optional:file:" + env.toAbsolutePath().toString().replace('\\', '/')
                + "[.properties]";
        return new SpringApplicationBuilder(AplicacionVacia.class)
                .web(WebApplicationType.NONE)
                .run("--spring.config.name=configuracion-inexistente",
                        "--spring.config.import=" + importacion);
    }

    /** Configuración sin ningún componente: solo sirve para que Spring prepare su entorno. */
    @Configuration(proxyBeanMethods = false)
    static class AplicacionVacia {
    }
}
