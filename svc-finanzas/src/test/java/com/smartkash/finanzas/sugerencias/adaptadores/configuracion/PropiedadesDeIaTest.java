package com.smartkash.finanzas.sugerencias.adaptadores.configuracion;

import com.smartkash.finanzas.sugerencias.adaptadores.consentimiento.ConsentimientoPorConfiguracion;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Pruebas de la configuración de la IA: un valor incoherente impide arrancar con un mensaje
 * claro, y el consentimiento fijo responde igual para cualquier usuario.
 */
class PropiedadesDeIaTest {

    private static final Duration TRES_SEGUNDOS = Duration.ofSeconds(3);

    @Test
    void acepta_una_configuracion_completa() {
        PropiedadesDeIa propiedades = new PropiedadesDeIa(PropiedadesDeIa.Proveedor.SIMULADO,
                PropiedadesDeIa.Consentimiento.DENEGADO, 30, TRES_SEGUNDOS);

        assertThat(propiedades.limites().sugerenciasDiarias()).isEqualTo(30);
        assertThat(propiedades.limites().tiempoMaximo()).isEqualTo(TRES_SEGUNDOS);
    }

    @Test
    void sin_proveedor_o_sin_consentimiento_no_arranca() {
        assertThatThrownBy(() -> new PropiedadesDeIa(null, PropiedadesDeIa.Consentimiento.DENEGADO, 30, TRES_SEGUNDOS))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("smartkash.ia.proveedor");
        assertThatThrownBy(() -> new PropiedadesDeIa(PropiedadesDeIa.Proveedor.SIMULADO, null, 30, TRES_SEGUNDOS))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("smartkash.ia.consentimiento");
    }

    @Test
    void una_cuota_negativa_o_un_tiempo_maximo_no_positivo_no_arranca() {
        assertThatThrownBy(() -> new PropiedadesDeIa(PropiedadesDeIa.Proveedor.SIMULADO,
                PropiedadesDeIa.Consentimiento.DENEGADO, -1, TRES_SEGUNDOS))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("smartkash.ia.sugerencias-diarias");
        assertThatThrownBy(() -> new PropiedadesDeIa(PropiedadesDeIa.Proveedor.SIMULADO,
                PropiedadesDeIa.Consentimiento.DENEGADO, 30, Duration.ZERO))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("smartkash.ia.tiempo-maximo");
        assertThatThrownBy(() -> new PropiedadesDeIa(PropiedadesDeIa.Proveedor.SIMULADO,
                PropiedadesDeIa.Consentimiento.DENEGADO, 30, null))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("smartkash.ia.tiempo-maximo");
    }

    @Test
    void el_consentimiento_por_configuracion_responde_igual_para_cualquier_usuario() {
        assertThat(new ConsentimientoPorConfiguracion(false).usoDeIaAutorizado(UUID.randomUUID())).isFalse();
        assertThat(new ConsentimientoPorConfiguracion(true).usoDeIaAutorizado(UUID.randomUUID())).isTrue();
    }
}
