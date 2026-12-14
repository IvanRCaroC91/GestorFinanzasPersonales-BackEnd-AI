package com.smartkash.asistente.resumenes.adaptadores.finanzas;

import com.smartkash.asistente.FinanzasFalso;
import com.smartkash.asistente.OllamaFalso;
import com.smartkash.asistente.resumenes.dominio.GastoDeCategoria;
import com.smartkash.asistente.resumenes.dominio.MesDeEvolucion;
import com.smartkash.asistente.resumenes.puertos.FinanzasNoDisponible;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Duration;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Pruebas del adaptador que lee de finanzas, contra un servidor HTTP falso: qué pide, cómo lee la
 * respuesta y que cualquier fallo termina en {@link FinanzasNoDisponible}, sin reintentos.
 */
class LecturaDeFinanzasHttpTest {

    private static final YearMonth MES = YearMonth.of(2026, 2);
    private static final String TOKEN = "token-de-ana";

    private final FinanzasFalso finanzas = FinanzasFalso.arrancar();
    private final LecturaDeFinanzasHttp lectura = lecturaDe(finanzas.direccion());

    @AfterEach
    void parar() {
        finanzas.close();
    }

    @Test
    void reenvia_el_token_del_usuario_a_las_rutas_de_los_informes() {
        lectura.ultimosMeses(MES, 4);
        lectura.gastoPorCategoria(MES);

        assertThat(finanzas.peticiones()).containsExactly(
                new FinanzasFalso.Peticion("/api/v1/dashboard/evolucion?mes=2026-02", "Bearer " + TOKEN),
                new FinanzasFalso.Peticion("/api/v1/dashboard/distribucion?mes=2026-02", "Bearer " + TOKEN));
    }

    @Test
    void de_los_doce_meses_se_queda_con_los_ultimos_y_conserva_los_decimales() {
        finanzas.ingreso(TOKEN, MES, "12345678901234567.10");
        finanzas.gasto(TOKEN, MES.minusMonths(3), UUID.randomUUID(), "Mercado", "0.30");

        List<MesDeEvolucion> meses = lectura.ultimosMeses(MES, 4);

        assertThat(meses).extracting(MesDeEvolucion::mes).containsExactly(
                YearMonth.of(2025, 11), YearMonth.of(2025, 12), YearMonth.of(2026, 1), MES);
        assertThat(meses.getFirst().gastos().toPlainString()).isEqualTo("0.30");
        assertThat(meses.getLast().ingresos().toPlainString()).isEqualTo("12345678901234567.10");
    }

    @Test
    void lee_el_gasto_de_cada_categoria() {
        UUID mercado = UUID.randomUUID();
        finanzas.gasto(TOKEN, MES, mercado, "Mercado", "500000.05");

        List<GastoDeCategoria> gastos = lectura.gastoPorCategoria(MES);

        assertThat(gastos).singleElement().satisfies(gasto -> {
            assertThat(gasto.categoriaId()).isEqualTo(mercado);
            assertThat(gasto.nombre()).isEqualTo("Mercado");
            assertThat(gasto.total().toPlainString()).isEqualTo("500000.05");
        });
        assertThat(lectura.gastoPorCategoria(MES.minusMonths(1))).isEmpty();
    }

    /** Incluye la redirección: seguirla podría llevar el token a otro sitio. */
    @ParameterizedTest
    @ValueSource(ints = {302, 400, 401, 403, 404, 500, 503})
    void una_respuesta_de_error_no_se_reintenta_ni_se_sigue(int estado) {
        finanzas.responderSiempre(estado, "");

        comprobarQueNoEstaDisponible(lectura);
        assertThat(finanzas.peticiones()).hasSize(2);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "null", "esto no es JSON", "[]", "{}", "{\"meses\":[]}",
            "{\"meses\":[null,null,null,null]}",
            "{\"meses\":[{\"mes\":\"2026-02\",\"ingresos\":1,\"gastos\":1}]}"})
    void una_evolucion_invalida_no_se_acepta(String cuerpo) {
        finanzas.responderEvolucion(200, cuerpo);

        assertThatThrownBy(() -> lectura.ultimosMeses(MES, 4)).isInstanceOf(FinanzasNoDisponible.class);
    }

    /** Cuatro meses bien formados, pero con un dato del último que no vale. */
    @ParameterizedTest
    @ValueSource(strings = {
            "{\"mes\":\"2026-03\",\"ingresos\":1,\"gastos\":1}",
            "{\"mes\":\"2026-02\",\"ingresos\":1}",
            "{\"mes\":\"2026-02\",\"ingresos\":1,\"gastos\":-1}",
            "{\"mes\":\"2026-02\",\"ingresos\":1.005,\"gastos\":1}"})
    void una_evolucion_con_un_mes_o_un_importe_incorrecto_no_se_acepta(String ultimo) {
        finanzas.responderEvolucion(200, """
                {"meses":[{"mes":"2025-11","ingresos":1,"gastos":1},{"mes":"2025-12","ingresos":1,"gastos":1},
                {"mes":"2026-01","ingresos":1,"gastos":1},%s]}""".formatted(ultimo));

        assertThatThrownBy(() -> lectura.ultimosMeses(MES, 4)).isInstanceOf(FinanzasNoDisponible.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "null", "esto no es JSON", "{}", "[null]",
            "[{\"nombre\":\"Mercado\",\"total\":1}]",
            "[{\"categoriaId\":\"7b0c1c1e-0000-4000-8000-000000000001\",\"nombre\":\"Mercado\"}]"})
    void una_distribucion_invalida_no_se_acepta(String cuerpo) {
        finanzas.responderDistribucion(200, cuerpo);

        assertThatThrownBy(() -> lectura.gastoPorCategoria(MES)).isInstanceOf(FinanzasNoDisponible.class);
    }

    @Test
    void si_tarda_mas_de_la_espera_maxima_se_abandona() {
        finanzas.responderLento();
        long inicio = System.nanoTime();

        assertThatThrownBy(() -> lectura.gastoPorCategoria(MES)).isInstanceOf(FinanzasNoDisponible.class);

        assertThat(Duration.ofNanos(System.nanoTime() - inicio)).isLessThan(Duration.ofSeconds(4));
    }

    @Test
    void si_esta_apagado_no_esta_disponible() {
        comprobarQueNoEstaDisponible(lecturaDe(OllamaFalso.direccionApagada()));
    }

    /** La excepción no arrastra la causa, que llevaría la dirección interna. */
    private static void comprobarQueNoEstaDisponible(LecturaDeFinanzasHttp lectura) {
        assertThatThrownBy(() -> lectura.ultimosMeses(MES, 4))
                .isInstanceOf(FinanzasNoDisponible.class).hasNoCause().hasMessageNotContaining("localhost");
        assertThatThrownBy(() -> lectura.gastoPorCategoria(MES))
                .isInstanceOf(FinanzasNoDisponible.class).hasNoCause().hasMessageNotContaining("localhost");
    }

    private static LecturaDeFinanzasHttp lecturaDe(String url) {
        return new LecturaDeFinanzasHttp(
                new PropiedadesDeFinanzas(url, Duration.ofSeconds(1), Duration.ofMillis(800)), () -> TOKEN);
    }
}
