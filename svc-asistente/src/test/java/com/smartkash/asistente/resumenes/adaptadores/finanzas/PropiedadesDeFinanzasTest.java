package com.smartkash.asistente.resumenes.adaptadores.finanzas;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Comprueba que una configuración incompleta de finanzas impide arrancar y dice qué falta. */
class PropiedadesDeFinanzasTest {

    private static final Duration SEGUNDO = Duration.ofSeconds(1);

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = " ")
    void sin_direccion_no_arranca(String url) {
        assertThatThrownBy(() -> new PropiedadesDeFinanzas(url, SEGUNDO, SEGUNDO))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("ASISTENTE_FINANZAS_URL");
    }

    @Test
    void sin_tiempos_maximos_positivos_no_arranca() {
        assertThatThrownBy(() -> new PropiedadesDeFinanzas("http://finanzas", Duration.ZERO, SEGUNDO))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("tiempo-conexion");
        assertThatThrownBy(() -> new PropiedadesDeFinanzas("http://finanzas", SEGUNDO, null))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("tiempo-lectura");
    }
}
