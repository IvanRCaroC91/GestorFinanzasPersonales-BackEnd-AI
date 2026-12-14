package com.smartkash.asistente.resumenes.adaptadores.configuracion;

import com.smartkash.asistente.ia.PropiedadesDeIa;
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
                PropiedadesDeIa.Consentimiento.DENEGADO, 10, TRES_SEGUNDOS);

        assertThat(propiedades.tiempoMaximo()).isEqualTo(TRES_SEGUNDOS);
        assertThat(propiedades.sugerenciasDiarias()).isEqualTo(10);
    }

    @Test
    void sin_proveedor_o_sin_consentimiento_no_arranca() {
        assertThatThrownBy(() -> new PropiedadesDeIa(null, PropiedadesDeIa.Consentimiento.DENEGADO,
                10, TRES_SEGUNDOS))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("smartkash.ia.proveedor");
        assertThatThrownBy(() -> new PropiedadesDeIa(PropiedadesDeIa.Proveedor.SIMULADO, null,
                10, TRES_SEGUNDOS))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("smartkash.ia.consentimiento");
    }

    @Test
    void una_cuota_diaria_negativa_no_arranca() {
        assertThatThrownBy(() -> new PropiedadesDeIa(PropiedadesDeIa.Proveedor.SIMULADO,
                PropiedadesDeIa.Consentimiento.DENEGADO, -1, TRES_SEGUNDOS))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("sugerencias-diarias");
    }

    @Test
    void un_tiempo_maximo_no_positivo_no_arranca() {
        assertThatThrownBy(() -> new PropiedadesDeIa(PropiedadesDeIa.Proveedor.SIMULADO,
                PropiedadesDeIa.Consentimiento.DENEGADO, 10, Duration.ZERO))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("smartkash.ia.tiempo-maximo");
        assertThatThrownBy(() -> new PropiedadesDeIa(PropiedadesDeIa.Proveedor.SIMULADO,
                PropiedadesDeIa.Consentimiento.DENEGADO, 10, null))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("smartkash.ia.tiempo-maximo");
    }
}
