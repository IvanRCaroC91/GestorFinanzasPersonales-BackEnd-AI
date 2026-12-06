package com.smartkash.finanzas.informes.dominio;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Cálculo de la ejecución de un presupuesto: porcentaje, disponible, estado y totales del mes.
 */
class EjecucionTest {

    @ParameterizedTest(name = "{1} de {0} = {2} % ({3})")
    @CsvSource(delimiter = '|', textBlock = """
            800000 | 0      | 0.00   | OK
            800000 | 639920 | 79.99  | OK
            800000 | 640000 | 80.00  | CERCA
            800000 | 800000 | 100.00 | CERCA
            800000 | 800080 | 100.01 | EXCEDIDO
            3      | 1      | 33.33  | OK
            3      | 2      | 66.67  | OK
            """)
    void el_porcentaje_se_redondea_a_dos_decimales_y_decide_el_estado(
            String limite, String ejecutado, String porcentaje, EstadoDePresupuesto estado) {
        EjecucionDeCategoria ejecucion = ejecucion("Mercado", limite, ejecutado);

        assertThat(ejecucion.porcentaje()).isEqualTo(new BigDecimal(porcentaje));
        assertThat(ejecucion.estado()).isEqualTo(estado);
    }

    @Test
    void el_disponible_puede_ser_negativo() {
        EjecucionDeCategoria excedida = ejecucion("Mercado", "800000", "900000");

        assertThat(excedida.disponible()).isEqualTo(new BigDecimal("-100000.00"));
        assertThat(excedida.estado()).isEqualTo(EstadoDePresupuesto.EXCEDIDO);
    }

    @Test
    void el_limite_debe_ser_positivo_y_el_ejecutado_no_negativo() {
        assertThatThrownBy(() -> ejecucion("Mercado", "0", "10")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ejecucion("Mercado", "10", "-1")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void el_mes_suma_lo_planificado_y_lo_ejecutado_y_ordena_de_mayor_a_menor_porcentaje() {
        EjecucionDeCategoria aseo = ejecucion("Aseo", "100000", "50000");
        EjecucionDeCategoria mercado = ejecucion("Mercado", "800000", "640000");
        EjecucionDeCategoria ropa = ejecucion("Ropa", "100000", "50000");

        EjecucionDelMes mes = new EjecucionDelMes(YearMonth.of(2026, 11), List.of(ropa, aseo, mercado),
                new BigDecimal("30000"));

        assertThat(mes.categorias()).containsExactly(mercado, aseo, ropa);
        assertThat(mes.totalPlanificado()).isEqualTo(new BigDecimal("1000000.00"));
        assertThat(mes.totalEjecutadoPresupuestado()).isEqualTo(new BigDecimal("740000.00"));
        assertThat(mes.gastoNoPresupuestado()).isEqualTo(new BigDecimal("30000.00"));
    }

    @Test
    void un_mes_sin_presupuestos_da_ceros() {
        EjecucionDelMes mes = new EjecucionDelMes(YearMonth.of(2026, 11), List.of(), BigDecimal.ZERO);

        assertThat(mes.totalPlanificado()).isEqualTo(new BigDecimal("0.00"));
        assertThat(mes.totalEjecutadoPresupuestado()).isEqualTo(new BigDecimal("0.00"));
        assertThat(mes.categorias()).isEmpty();
    }

    private static EjecucionDeCategoria ejecucion(String nombre, String limite, String ejecutado) {
        return new EjecucionDeCategoria(UUID.randomUUID(), nombre, new BigDecimal(limite), new BigDecimal(ejecutado));
    }
}
