package com.smartkash.asistente.resumenes.adaptadores.configuracion;

import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Pruebas de la configuración de la IA: un valor incoherente impide arrancar con un mensaje
 * claro.
 */
class PropiedadesDeIaTest {

    private static final Duration TRES_SEGUNDOS = Duration.ofSeconds(3);

    @Test
    void acepta_una_configuracion_completa() {
        PropiedadesDeIa propiedades = new PropiedadesDeIa(PropiedadesDeIa.Proveedor.SIMULADO,
                PropiedadesDeIa.Consentimiento.DENEGADO, TRES_SEGUNDOS);

        assertThat(propiedades.tiempoMaximo()).isEqualTo(TRES_SEGUNDOS);
    }

    @Test
    void sin_proveedor_o_sin_consentimiento_no_arranca() {
        assertThatThrownBy(() -> new PropiedadesDeIa(null, PropiedadesDeIa.Consentimiento.DENEGADO, TRES_SEGUNDOS))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("smartkash.ia.proveedor");
        assertThatThrownBy(() -> new PropiedadesDeIa(PropiedadesDeIa.Proveedor.SIMULADO, null, TRES_SEGUNDOS))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("smartkash.ia.consentimiento");
    }

    @Test
    void un_tiempo_maximo_no_positivo_no_arranca() {
        assertThatThrownBy(() -> new PropiedadesDeIa(PropiedadesDeIa.Proveedor.SIMULADO,
                PropiedadesDeIa.Consentimiento.DENEGADO, Duration.ZERO))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("smartkash.ia.tiempo-maximo");
        assertThatThrownBy(() -> new PropiedadesDeIa(PropiedadesDeIa.Proveedor.SIMULADO,
                PropiedadesDeIa.Consentimiento.DENEGADO, null))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("smartkash.ia.tiempo-maximo");
    }
}
