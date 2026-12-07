package com.smartkash.finanzas.presupuestos.dominio;

import org.junit.jupiter.api.Test;

import java.time.YearMonth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Pruebas de la copia de presupuestos entre meses y de su resultado. */
class CopiaDePresupuestosTest {

    private static final YearMonth OCTUBRE = YearMonth.of(2026, 10);
    private static final YearMonth NOVIEMBRE = YearMonth.of(2026, 11);

    @Test
    void una_copia_entre_meses_distintos_conserva_origen_y_destino() {
        CopiaDePresupuestos copia = new CopiaDePresupuestos(OCTUBRE, NOVIEMBRE);

        assertThat(copia.origen()).isEqualTo(OCTUBRE);
        assertThat(copia.destino()).isEqualTo(NOVIEMBRE);
    }

    @Test
    void copiar_un_mes_sobre_si_mismo_se_rechaza() {
        assertThatThrownBy(() -> new CopiaDePresupuestos(OCTUBRE, OCTUBRE)).isInstanceOf(MesesDeCopiaIguales.class);
    }

    @Test
    void origen_y_destino_son_obligatorios() {
        assertThatThrownBy(() -> new CopiaDePresupuestos(null, NOVIEMBRE)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new CopiaDePresupuestos(OCTUBRE, null)).isInstanceOf(NullPointerException.class);
    }

    @Test
    void el_resultado_cuenta_creados_y_omitidos_sin_negativos() {
        ResultadoCopia resultado = ResultadoCopia.de(5, 4);

        assertThat(resultado.creados()).isEqualTo(4);
        assertThat(resultado.omitidos()).isEqualTo(1);
        assertThatThrownBy(() -> new ResultadoCopia(-1, 0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ResultadoCopia.de(3, 4)).isInstanceOf(IllegalArgumentException.class);
    }
}
