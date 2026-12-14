package com.smartkash.finanzas.sugerencias.dominio;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Coherencia de una sugerencia: sin categoría solo con origen NINGUNA, y confianza entre 0 y 1.
 */
class SugerenciaTest {

    private final UUID categoria = UUID.randomUUID();

    @Test
    void la_regla_del_usuario_tiene_confianza_uno() {
        Sugerencia sugerencia = Sugerencia.porReglaDeUsuario(categoria);

        assertThat(sugerencia.categoriaId()).isEqualTo(categoria);
        assertThat(sugerencia.origen()).isEqualTo(OrigenDeSugerencia.REGLA_USUARIO);
        assertThat(sugerencia.confianza()).isEqualTo(new BigDecimal("1.00"));
        assertThat(sugerencia.motivo()).isEqualTo(MotivoDeSugerencia.REGLA_DE_COMERCIO);
    }

    @Test
    void la_sugerencia_de_ia_guarda_la_confianza_con_dos_decimales() {
        Sugerencia sugerencia = Sugerencia.porIa(categoria, new BigDecimal("0.666"));

        assertThat(sugerencia.origen()).isEqualTo(OrigenDeSugerencia.IA);
        assertThat(sugerencia.confianza()).isEqualTo(new BigDecimal("0.67"));
        assertThat(sugerencia.motivo()).isEqualTo(MotivoDeSugerencia.RESPUESTA_DEL_PROVEEDOR);
    }

    @Test
    void ninguna_no_tiene_categoria_ni_confianza() {
        Sugerencia sugerencia = Sugerencia.ninguna(MotivoDeSugerencia.FALLO_DEL_PROVEEDOR);

        assertThat(sugerencia.categoriaId()).isNull();
        assertThat(sugerencia.confianza()).isNull();
        assertThat(sugerencia.origen()).isEqualTo(OrigenDeSugerencia.NINGUNA);
        assertThat(sugerencia.motivo()).isEqualTo(MotivoDeSugerencia.FALLO_DEL_PROVEEDOR);
    }

    @Test
    void la_confianza_debe_estar_entre_cero_y_uno() {
        assertThatThrownBy(() -> Sugerencia.porIa(categoria, new BigDecimal("1.01")))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Sugerencia.porIa(categoria, new BigDecimal("-0.01")))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(Sugerencia.porIa(categoria, BigDecimal.ZERO).confianza()).isEqualTo(new BigDecimal("0.00"));
        assertThat(Sugerencia.porIa(categoria, BigDecimal.ONE).confianza()).isEqualTo(new BigDecimal("1.00"));
    }

    @Test
    void una_sugerencia_con_categoria_no_puede_tener_origen_ninguna() {
        assertThatThrownBy(() -> new Sugerencia(categoria, OrigenDeSugerencia.NINGUNA, BigDecimal.ONE,
                MotivoDeSugerencia.FALLO_DEL_PROVEEDOR))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void una_sugerencia_sin_categoria_debe_tener_origen_ninguna() {
        assertThatThrownBy(() -> new Sugerencia(null, OrigenDeSugerencia.IA, null,
                MotivoDeSugerencia.RESPUESTA_DEL_PROVEEDOR))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void el_motivo_debe_concordar_con_el_origen() {
        assertThatThrownBy(() -> Sugerencia.ninguna(MotivoDeSugerencia.REGLA_DE_COMERCIO))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Sugerencia(categoria, OrigenDeSugerencia.IA, BigDecimal.ONE,
                MotivoDeSugerencia.REGLA_DE_COMERCIO))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
