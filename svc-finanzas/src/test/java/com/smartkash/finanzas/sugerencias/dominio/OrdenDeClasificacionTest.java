package com.smartkash.finanzas.sugerencias.dominio;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Decisiones del orden de clasificación que no dependen de nada externo: la regla del usuario
 * primero y, después, la validación de lo que responda el proveedor.
 */
class OrdenDeClasificacionTest {

    private final CategoriaCandidata transporte = new CategoriaCandidata(UUID.randomUUID(), "Transporte");
    private final CategoriaCandidata mercado = new CategoriaCandidata(UUID.randomUUID(), "Mercado");
    private final List<CategoriaCandidata> candidatas = List.of(transporte, mercado);

    // ---------- Paso 1: regla del usuario ----------

    @Test
    void la_regla_del_comercio_resuelve_sin_ia() {
        Optional<Sugerencia> resultado = OrdenDeClasificacion.resolverSinIa(Optional.of(transporte.id()), candidatas);

        assertThat(resultado).contains(Sugerencia.porReglaDeUsuario(transporte.id()));
    }

    @Test
    void una_regla_cuya_categoria_no_esta_entre_las_candidatas_no_se_aplica() {
        Optional<Sugerencia> resultado =
                OrdenDeClasificacion.resolverSinIa(Optional.of(UUID.randomUUID()), candidatas);

        assertThat(resultado).isEmpty();
    }

    @Test
    void sin_regla_queda_pendiente_de_la_ia() {
        assertThat(OrdenDeClasificacion.resolverSinIa(Optional.empty(), candidatas)).isEmpty();
    }

    @Test
    void sin_candidatas_no_hay_sugerencia_posible() {
        assertThat(OrdenDeClasificacion.resolverSinIa(Optional.empty(), List.of()))
                .contains(Sugerencia.ninguna(MotivoDeSugerencia.SIN_CANDIDATAS));
    }

    // ---------- Paso 3: respuesta del proveedor ----------

    @Test
    void una_respuesta_valida_se_convierte_en_sugerencia_de_ia() {
        Sugerencia sugerencia = OrdenDeClasificacion.interpretar(
                Optional.of(new RespuestaDelProveedor(mercado.id(), new BigDecimal("0.83"))), candidatas);

        assertThat(sugerencia).isEqualTo(Sugerencia.porIa(mercado.id(), new BigDecimal("0.83")));
    }

    @Test
    void sin_respuesta_no_hay_sugerencia() {
        assertThat(OrdenDeClasificacion.interpretar(Optional.empty(), candidatas))
                .isEqualTo(Sugerencia.ninguna(MotivoDeSugerencia.SIN_RESPUESTA_DEL_PROVEEDOR));
    }

    @Test
    void una_categoria_que_no_esta_entre_las_candidatas_se_descarta() {
        Sugerencia sugerencia = OrdenDeClasificacion.interpretar(
                Optional.of(new RespuestaDelProveedor(UUID.randomUUID(), new BigDecimal("0.99"))), candidatas);

        assertThat(sugerencia).isEqualTo(Sugerencia.ninguna(MotivoDeSugerencia.RESPUESTA_DESCARTADA));
    }

    @Test
    void una_confianza_fuera_de_rango_se_descarta() {
        assertThat(OrdenDeClasificacion.interpretar(
                Optional.of(new RespuestaDelProveedor(mercado.id(), new BigDecimal("1.5"))), candidatas))
                .isEqualTo(Sugerencia.ninguna(MotivoDeSugerencia.RESPUESTA_DESCARTADA));
        assertThat(OrdenDeClasificacion.interpretar(
                Optional.of(new RespuestaDelProveedor(mercado.id(), new BigDecimal("-0.2"))), candidatas))
                .isEqualTo(Sugerencia.ninguna(MotivoDeSugerencia.RESPUESTA_DESCARTADA));
    }
}
