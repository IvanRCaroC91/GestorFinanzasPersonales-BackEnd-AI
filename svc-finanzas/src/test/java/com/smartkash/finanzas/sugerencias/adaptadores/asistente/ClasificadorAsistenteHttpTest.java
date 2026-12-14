package com.smartkash.finanzas.sugerencias.adaptadores.asistente;

import com.smartkash.finanzas.sugerencias.dominio.CategoriaCandidata;
import com.smartkash.finanzas.sugerencias.dominio.ConsultaDeSugerencia;
import com.smartkash.finanzas.sugerencias.dominio.TipoDeMovimiento;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ClasificadorAsistenteHttpTest {

    private static final UUID CATEGORIA = UUID.randomUUID();
    private static final ConsultaDeSugerencia CONSULTA = new ConsultaDeSugerencia(
            "Compra de mercado", "Tienda", null, new BigDecimal("23000.00"), TipoDeMovimiento.GASTO);
    private static final List<CategoriaCandidata> CATEGORIAS = List.of(
            new CategoriaCandidata(CATEGORIA, "Mercado"));

    private final AtomicReference<Integer> estado = new AtomicReference<>(200);
    private final AtomicReference<String> respuesta = new AtomicReference<>("""
            {"categoriaId":"%s","origen":"IA","confianza":0.87}
            """.formatted(CATEGORIA));
    private final AtomicReference<String> autorizacion = new AtomicReference<>();
    private final AtomicReference<String> cuerpo = new AtomicReference<>();
    private HttpServer servidor;
    private ClasificadorAsistenteHttp clasificador;

    @BeforeEach
    void iniciarServidor() throws IOException {
        servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.createContext("/interno/clasificar", intercambio -> {
            autorizacion.set(intercambio.getRequestHeaders().getFirst("Authorization"));
            cuerpo.set(new String(intercambio.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] contenido = respuesta.get().getBytes(StandardCharsets.UTF_8);
            intercambio.getResponseHeaders().set("Content-Type", "application/json");
            intercambio.sendResponseHeaders(estado.get(), contenido.length);
            try (var salida = intercambio.getResponseBody()) {
                salida.write(contenido);
            }
        });
        servidor.start();
        clasificador = new ClasificadorAsistenteHttp(new PropiedadesDelAsistente(
                "http://127.0.0.1:" + servidor.getAddress().getPort(),
                Duration.ofSeconds(1), Duration.ofSeconds(2)));
    }

    @AfterEach
    void detenerServidor() {
        servidor.stop(0);
    }

    @Test
    void reenvia_el_token_y_solo_los_datos_necesarios_para_clasificar() {
        var resultado = clasificador.clasificar(CONSULTA, CATEGORIAS, "token-del-usuario");

        assertThat(resultado).isPresent();
        assertThat(autorizacion).hasValue("Bearer token-del-usuario");
        assertThat(cuerpo.get()).contains("\"descripcion\":\"Compra de mercado\"", "\"tipo\":\"GASTO\"",
                CATEGORIA.toString(), "Mercado");
        assertThat(cuerpo.get()).doesNotContain("usuario", "token-del-usuario", "nit");
    }

    @Test
    void respuesta_ninguna_se_convierte_en_resultado_vacio() {
        respuesta.set("{\"categoriaId\":null,\"origen\":\"NINGUNA\",\"confianza\":null}");

        assertThat(clasificador.clasificar(CONSULTA, CATEGORIAS, "token-del-usuario")).isEmpty();
    }

    @Test
    void error_http_o_respuesta_invalida_se_informa_al_caso_de_uso() {
        estado.set(503);
        assertThatThrownBy(() -> clasificador.clasificar(CONSULTA, CATEGORIAS, "token-del-usuario"))
                .isInstanceOf(IllegalStateException.class);

        estado.set(200);
        respuesta.set("{\"origen\":\"OTRO\"}");
        assertThatThrownBy(() -> clasificador.clasificar(CONSULTA, CATEGORIAS, "token-del-usuario"))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void no_envia_una_peticion_sin_token() {
        assertThatThrownBy(() -> clasificador.clasificar(CONSULTA, CATEGORIAS, " "))
                .isInstanceOf(IllegalStateException.class);
        assertThat(autorizacion.get()).isNull();
    }
}
