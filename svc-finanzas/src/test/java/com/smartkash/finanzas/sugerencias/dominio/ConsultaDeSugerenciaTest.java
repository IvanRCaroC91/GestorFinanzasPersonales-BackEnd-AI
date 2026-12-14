package com.smartkash.finanzas.sugerencias.dominio;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ConsultaDeSugerenciaTest {

    @Test
    void normaliza_el_texto_y_el_comercio_opcional() {
        ConsultaDeSugerencia consulta = new ConsultaDeSugerencia(
                "  Medicamentos ", "   ", null, new BigDecimal("45300"), TipoDeMovimiento.GASTO);

        assertThat(consulta.descripcion()).isEqualTo("Medicamentos");
        assertThat(consulta.comercio()).isNull();
        assertThat(consulta.importe()).isEqualTo(new BigDecimal("45300.00"));
    }

    @Test
    void exige_descripcion_importe_positivo_y_tipo() {
        assertThatThrownBy(() -> new ConsultaDeSugerencia(" ", null, null, BigDecimal.TEN,
                TipoDeMovimiento.GASTO)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ConsultaDeSugerencia("Pago", null, null, BigDecimal.ZERO,
                TipoDeMovimiento.GASTO)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ConsultaDeSugerencia("Pago", null, null, new BigDecimal("1.005"),
                TipoDeMovimiento.GASTO)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ConsultaDeSugerencia("Pago", null, null, BigDecimal.TEN, null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void respeta_los_largos_maximos_de_la_peticion() {
        assertThatThrownBy(() -> new ConsultaDeSugerencia("x".repeat(501), null, null, BigDecimal.TEN,
                TipoDeMovimiento.GASTO)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ConsultaDeSugerencia("Pago", "x".repeat(101), null, BigDecimal.TEN,
                TipoDeMovimiento.GASTO)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ConsultaDeSugerencia("Pago", null, "9".repeat(21), BigDecimal.TEN,
                TipoDeMovimiento.GASTO)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void elemento_de_lote_exige_clave_de_hasta_cuarenta_caracteres() {
        ConsultaDeSugerencia consulta = new ConsultaDeSugerencia("Pago", null, null, BigDecimal.TEN,
                TipoDeMovimiento.GASTO);

        assertThat(new ElementoAClasificar(" l-1 ", consulta).clave()).isEqualTo("l-1");
        assertThatThrownBy(() -> new ElementoAClasificar("", consulta)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ElementoAClasificar("x".repeat(41), consulta))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
