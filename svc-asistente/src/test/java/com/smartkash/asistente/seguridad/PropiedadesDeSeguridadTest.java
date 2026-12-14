package com.smartkash.asistente.seguridad;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Comprueba que la configuración de seguridad incompleta se rechaza nombrando la variable que falta. */
class PropiedadesDeSeguridadTest {

    /**
     * Sin dirección de claves no se crea.
     *
     * @param valor dirección ausente o en blanco
     */
    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = " ")
    void rechaza_la_direccion_de_claves_ausente_o_en_blanco(String valor) {
        assertThatThrownBy(() -> new PropiedadesDeSeguridad(valor, "https://identidad.pruebas.invalid"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("ASISTENTE_JWKS_URI");
    }

    /**
     * Sin emisor no se crea.
     *
     * @param valor emisor ausente o en blanco
     */
    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = " ")
    void rechaza_el_emisor_ausente_o_en_blanco(String valor) {
        assertThatThrownBy(() -> new PropiedadesDeSeguridad(
                "http://identidad.pruebas.invalid/.well-known/jwks.json", valor))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("ASISTENTE_TOKEN_EMISOR");
    }
}
