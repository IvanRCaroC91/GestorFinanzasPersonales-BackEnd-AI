package com.smartkash.asistente.resumenes;

import com.smartkash.asistente.OllamaFalso;
import com.smartkash.asistente.resumenes.adaptadores.ia.RedactorOllama;
import com.smartkash.asistente.resumenes.aplicacion.GenerarResumenDelMes;
import com.smartkash.asistente.resumenes.dominio.OrigenDeResumen;
import com.smartkash.asistente.resumenes.dominio.Resumen;
import com.smartkash.asistente.ia.ClienteDeOllama;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Pruebas del resumen del mes redactado por Ollama, contra un servidor HTTP falso. El caso de
 * uso sigue siendo el que decide: el texto del modelo solo se acepta si sus cifras están en los
 * hechos.
 */
class ResumenConOllamaTest {

    private static final YearMonth MES = YearMonth.of(2026, 11);
    private static final Duration TIEMPO_MAXIMO = Duration.ofSeconds(5);
    private static final UUID USUARIO = UUID.randomUUID();
    private static final String CATEGORIA_CON_TELEFONO = "Celular 3001234567";

    private final LecturaDeFinanzasFalsa lectura = new LecturaDeFinanzasFalsa();
    private final OllamaFalso ollama = OllamaFalso.arrancar();

    /** Noviembre: gastos de 634.000; la categoría que más subió pasa de 100.000 a 134.000 (34 %). */
    ResumenConOllamaTest() {
        UUID mercado = UUID.randomUUID();
        UUID celular = UUID.randomUUID();
        for (int i = 3; i >= 1; i--) {
            lectura.mes(MES.minusMonths(i), "3000000", "600000");
            lectura.gasto(MES.minusMonths(i), mercado, "Mercado", "500000");
            lectura.gasto(MES.minusMonths(i), celular, CATEGORIA_CON_TELEFONO, "100000");
        }
        lectura.mes(MES, "3000000", "634000");
        lectura.gasto(MES, mercado, "Mercado", "500000");
        lectura.gasto(MES, celular, CATEGORIA_CON_TELEFONO, "134000");
    }

    @AfterEach
    void parar() {
        ollama.close();
    }

    @Test
    void una_respuesta_valida_es_el_texto_del_resumen_y_al_modelo_llegan_los_nombres_depurados() {
        String texto = "En noviembre de 2026 gastaste $634.000. La categoría que más subió fue Celular: "
                + "$134.000, un 34 % por encima de su promedio.";
        ollama.responder(texto);

        Resumen resumen = generar(ollama.direccion());

        assertThat(resumen.origen()).isEqualTo(OrigenDeResumen.IA);
        assertThat(resumen.texto()).isEqualTo(texto);
        String enviado = ollama.recibidos().getFirst();
        assertThat(enviado).contains("qwen2.5:3b", "Celular [teléfono]", "$134.000", "34 %", "\"temperature\"");
        assertThat(enviado).doesNotContain("3001234567", USUARIO.toString());
    }

    @ParameterizedTest
    @ValueSource(strings = {"Gastaste $634.000 y ahorraste un 47 % más que el año pasado.", "", "   "})
    void una_respuesta_inservible_o_con_cifras_inventadas_produce_la_plantilla(String contenido) {
        ollama.responder(contenido);

        Resumen resumen = generar(ollama.direccion());

        assertThat(resumen.origen()).isEqualTo(OrigenDeResumen.PLANTILLA);
        assertThat(resumen.texto()).doesNotContain("47").contains("$634.000");
    }

    @Test
    void con_ollama_apagado_se_usa_la_plantilla_sin_error() {
        Resumen resumen = generar(OllamaFalso.direccionApagada());

        assertThat(resumen.origen()).isEqualTo(OrigenDeResumen.PLANTILLA);
    }

    private Resumen generar(String direccion) {
        RedactorOllama redactor = new RedactorOllama(ClienteDeOllama.crear(direccion, "qwen2.5:3b", TIEMPO_MAXIMO));
        return new GenerarResumenDelMes(lectura, usuario -> true, redactor, TIEMPO_MAXIMO,
                Clock.fixed(Instant.parse("2026-12-07T15:00:00Z"), ZoneOffset.UTC)).generar(USUARIO, MES);
    }
}
