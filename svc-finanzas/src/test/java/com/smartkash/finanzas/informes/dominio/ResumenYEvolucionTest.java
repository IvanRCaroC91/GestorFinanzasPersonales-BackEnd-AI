package com.smartkash.finanzas.informes.dominio;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Indicadores del resumen del mes y serie de doce meses con sus variaciones.
 */
class ResumenYEvolucionTest {

    private static final YearMonth NOVIEMBRE = YearMonth.of(2026, 11);

    // ---------- Resumen ----------

    @Test
    void el_balance_es_ingresos_menos_gastos() {
        ResumenDelMes resumen = resumen("3000000", "2100000", 5, "1500000", null);

        assertThat(resumen.ingresos()).isEqualTo(new BigDecimal("3000000.00"));
        assertThat(resumen.gastos()).isEqualTo(new BigDecimal("2100000.00"));
        assertThat(resumen.balance()).isEqualTo(new BigDecimal("900000.00"));
        assertThat(resumen.sinDatos()).isFalse();
    }

    @Test
    void el_balance_puede_ser_negativo() {
        assertThat(resumen("1000000", "1250000.50", 2, "0", null).balance())
                .isEqualTo(new BigDecimal("-250000.50"));
    }

    @Test
    void un_mes_sin_movimientos_efectivos_no_tiene_datos() {
        ResumenDelMes vacio = resumen("0", "0", 0, "0", null);

        assertThat(vacio.sinDatos()).isTrue();
        assertThat(vacio.balance()).isEqualTo(new BigDecimal("0.00"));
    }

    @Test
    void sin_datos_de_deudas_el_disponible_tras_compromisos_es_nulo() {
        ResumenDelMes resumen = resumen("3000000", "2100000", 5, "1500000", null);

        assertThat(resumen.datosDeudasDisponibles()).isFalse();
        assertThat(resumen.cuotasPendientes()).isNull();
        assertThat(resumen.disponibleTrasCompromisos()).isNull();
    }

    @Test
    void con_datos_de_deudas_el_disponible_resta_cuotas_y_recurrentes_del_saldo() {
        ResumenDelMes resumen = new ResumenDelMes(
                new CifrasDelMes(NOVIEMBRE, BigDecimal.ZERO, BigDecimal.ZERO, 0, new BigDecimal("1500000")),
                new BigDecimal("200000"), new BigDecimal("1400000"));

        assertThat(resumen.datosDeudasDisponibles()).isTrue();
        assertThat(resumen.disponibleTrasCompromisos()).isEqualTo(new BigDecimal("-100000.00"));
    }

    @Test
    void el_saldo_calculado_puede_ser_negativo_pero_ingresos_y_gastos_no() {
        assertThat(resumen("0", "0", 0, "-50000", null).saldoCalculadoTotal())
                .isEqualTo(new BigDecimal("-50000.00"));
        assertThatThrownBy(() -> resumen("-1", "0", 0, "0", null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> resumen("0", "0", -1, "0", null)).isInstanceOf(IllegalArgumentException.class);
    }

    // ---------- Evolución ----------

    @ParameterizedTest(name = "{0} → {1} = {2}")
    @CsvSource(delimiter = '|', textBlock = """
            1000000 | 1200000 | 20.00
            1200000 | 1000000 | -16.67
            1000000 | 0       | -100.00
            0       | 1200000 |
            """)
    void la_variacion_frente_al_mes_anterior_es_nula_si_el_anterior_es_cero(
            String anterior, String actual, BigDecimal esperada) {
        Evolucion evolucion = evolucion("0", "0", anterior, actual);

        assertThat(evolucion.variacionMesAnterior()).isEqualTo(esperada);
    }

    @Test
    void la_variacion_frente_al_promedio_usa_los_tres_meses_previos() {
        Evolucion evolucion = evolucion("1200000", "800000", "1000000", "1200000");

        assertThat(evolucion.variacionPromedio3Meses()).isEqualTo(new BigDecimal("20.00"));
    }

    @Test
    void sin_gasto_en_los_tres_meses_previos_la_variacion_frente_al_promedio_es_nula() {
        assertThat(evolucion("0", "0", "0", "500").variacionPromedio3Meses()).isNull();
    }

    @Test
    void la_serie_tiene_doce_meses_consecutivos_y_ordenados() {
        List<MesDeEvolucion> once = serie("0", "0", "0", "0").subList(1, 12);
        List<MesDeEvolucion> desordenada = new ArrayList<>(serie("0", "0", "0", "0"));
        desordenada.add(0, desordenada.remove(11));

        assertThatThrownBy(() -> new Evolucion(once)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Evolucion(desordenada)).isInstanceOf(IllegalArgumentException.class);
        assertThat(new Evolucion(serie("0", "0", "0", "0")).meses()).hasSize(12)
                .first().extracting(MesDeEvolucion::mes).isEqualTo(NOVIEMBRE.minusMonths(11));
    }

    private static ResumenDelMes resumen(String ingresos, String gastos, long registros, String saldo,
                                         String cuotas) {
        return new ResumenDelMes(new CifrasDelMes(NOVIEMBRE, new BigDecimal(ingresos), new BigDecimal(gastos),
                registros, new BigDecimal(saldo)), BigDecimal.ZERO, cuotas == null ? null : new BigDecimal(cuotas));
    }

    private static Evolucion evolucion(String hace3, String hace2, String anterior, String actual) {
        return new Evolucion(serie(hace3, hace2, anterior, actual));
    }

    /** Doce meses hasta noviembre; los cuatro últimos con el gasto indicado y el resto sin registros. */
    private static List<MesDeEvolucion> serie(String hace3, String hace2, String anterior, String actual) {
        List<MesDeEvolucion> meses = new ArrayList<>();
        for (int i = 11; i >= 4; i--) {
            meses.add(new MesDeEvolucion(NOVIEMBRE.minusMonths(i), BigDecimal.ZERO, BigDecimal.ZERO, true));
        }
        String[] gastos = {hace3, hace2, anterior, actual};
        for (int i = 3; i >= 0; i--) {
            BigDecimal gasto = new BigDecimal(gastos[3 - i]);
            meses.add(new MesDeEvolucion(NOVIEMBRE.minusMonths(i), BigDecimal.ZERO, gasto, gasto.signum() == 0));
        }
        return meses;
    }
}
