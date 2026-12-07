package com.smartkash.finanzas.sugerencias.dominio;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Validación de lo que se pide clasificar y minimización de lo que se envía al proveedor.
 */
class ConsultaYSolicitudTest {

    private final CategoriaCandidata salud = new CategoriaCandidata(UUID.randomUUID(), "Salud");

    // ---------- Consulta ----------

    @Test
    void la_consulta_quita_espacios_y_deja_el_comercio_vacio_como_nulo() {
        ConsultaDeSugerencia consulta = new ConsultaDeSugerencia(
                "  Medicamentos ", "   ", null, new BigDecimal("45300"), TipoDeMovimiento.GASTO);

        assertThat(consulta.descripcion()).isEqualTo("Medicamentos");
        assertThat(consulta.comercio()).isNull();
        assertThat(consulta.importe()).isEqualTo(new BigDecimal("45300.00"));
    }

    @Test
    void la_consulta_exige_descripcion_importe_positivo_y_tipo() {
        assertThatThrownBy(() -> new ConsultaDeSugerencia(" ", null, null, BigDecimal.TEN, TipoDeMovimiento.GASTO))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ConsultaDeSugerencia("Pago", null, null, BigDecimal.ZERO, TipoDeMovimiento.GASTO))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ConsultaDeSugerencia("Pago", null, null, new BigDecimal("1.005"),
                TipoDeMovimiento.GASTO))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ConsultaDeSugerencia("Pago", null, null, BigDecimal.TEN, null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void la_consulta_respeta_los_largos_maximos() {
        assertThatThrownBy(() -> new ConsultaDeSugerencia("x".repeat(501), null, null, BigDecimal.TEN,
                TipoDeMovimiento.GASTO))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ConsultaDeSugerencia("Pago", "x".repeat(101), null, BigDecimal.TEN,
                TipoDeMovimiento.GASTO))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ConsultaDeSugerencia("Pago", null, "9".repeat(21), BigDecimal.TEN,
                TipoDeMovimiento.GASTO))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void el_elemento_de_un_lote_exige_una_clave_de_hasta_cuarenta_caracteres() {
        ConsultaDeSugerencia consulta = new ConsultaDeSugerencia("Pago", null, null, BigDecimal.TEN,
                TipoDeMovimiento.GASTO);

        assertThat(new ElementoAClasificar(" l-1 ", consulta).clave()).isEqualTo("l-1");
        assertThatThrownBy(() -> new ElementoAClasificar("", consulta)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ElementoAClasificar("x".repeat(41), consulta))
                .isInstanceOf(IllegalArgumentException.class);
    }

    // ---------- Solicitud al proveedor ----------

    @Test
    void la_solicitud_lleva_el_texto_depurado_el_importe_aproximado_y_las_candidatas() {
        ConsultaDeSugerencia consulta = new ConsultaDeSugerencia(
                "Pago a juan@mail.com 3001234567 cc 1023456789", "Droguería de juan@mail.com", "900123456",
                new BigDecimal("45321.50"), TipoDeMovimiento.GASTO);

        SolicitudAlProveedor solicitud = SolicitudAlProveedor.minimizar(consulta, List.of(salud));

        assertThat(solicitud.descripcion()).isEqualTo("Pago a [correo] [teléfono] cc [número]");
        assertThat(solicitud.comercio()).isEqualTo("Droguería de [correo]");
        assertThat(solicitud.tipo()).isEqualTo(TipoDeMovimiento.GASTO);
        assertThat(solicitud.importeAproximado()).isEqualTo(new BigDecimal("45000"));
        assertThat(solicitud.candidatas()).containsExactly(salud);
    }

    @Test
    void la_solicitud_tambien_depura_los_nombres_de_las_candidatas() {
        UUID id = UUID.randomUUID();
        ConsultaDeSugerencia consulta = new ConsultaDeSugerencia("Regalo", null, null, BigDecimal.TEN,
                TipoDeMovimiento.GASTO);

        SolicitudAlProveedor solicitud = SolicitudAlProveedor.minimizar(consulta,
                List.of(new CategoriaCandidata(id, "Regalos 3001234567")));

        assertThat(solicitud.candidatas()).containsExactly(new CategoriaCandidata(id, "Regalos [teléfono]"));
    }

    @ParameterizedTest
    @CsvSource({
            "45321.50, 45000",
            "1234567.00, 1200000",
            "999.99, 1000",
            "8750, 8800",
            "12, 12",
            "0.57, 0.57"
    })
    void el_importe_se_redondea_a_dos_cifras_significativas(String exacto, String aproximado) {
        assertThat(SolicitudAlProveedor.aproximar(new BigDecimal(exacto))).isEqualByComparingTo(aproximado);
    }

    @Test
    void no_se_puede_construir_una_solicitud_con_texto_sin_depurar() {
        assertThatThrownBy(() -> new SolicitudAlProveedor("Pago a juan@mail.com", null, TipoDeMovimiento.GASTO,
                BigDecimal.TEN, List.of(salud)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new SolicitudAlProveedor("Pago", "Tienda 3001234567", TipoDeMovimiento.GASTO,
                BigDecimal.TEN, List.of(salud)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void una_solicitud_necesita_al_menos_una_candidata() {
        assertThatThrownBy(() -> new SolicitudAlProveedor("Pago", null, TipoDeMovimiento.GASTO, BigDecimal.TEN,
                List.of()))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
