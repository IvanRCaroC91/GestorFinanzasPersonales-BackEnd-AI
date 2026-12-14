package com.smartkash.asistente.clasificacion.dominio;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SolicitudAlProveedorTest {

    private final CategoriaCandidata salud = new CategoriaCandidata(UUID.randomUUID(), "Salud");

    @Test
    void construye_la_carga_con_textos_depurados_importe_aproximado_y_candidatas() {
        ConsultaDeClasificacion consulta = new ConsultaDeClasificacion(
                "Pago a juan@mail.com 3001234567 cc 1023456789", "Droguería de juan@mail.com",
                new BigDecimal("45321.50"), TipoDeMovimiento.GASTO, List.of(salud));

        SolicitudAlProveedor solicitud = SolicitudAlProveedor.minimizar(consulta);

        assertThat(solicitud.descripcion()).isEqualTo("Pago a [correo] [teléfono] cc [número]");
        assertThat(solicitud.comercio()).isEqualTo("Droguería de [correo]");
        assertThat(solicitud.tipo()).isEqualTo(TipoDeMovimiento.GASTO);
        assertThat(solicitud.importeAproximado()).isEqualTo(new BigDecimal("45000"));
        assertThat(solicitud.candidatas()).containsExactly(salud);
    }

    @Test
    void tambien_depura_los_nombres_de_las_candidatas() {
        UUID id = UUID.randomUUID();
        ConsultaDeClasificacion consulta = new ConsultaDeClasificacion("Regalo", null, BigDecimal.TEN,
                TipoDeMovimiento.GASTO, List.of(new CategoriaCandidata(id, "Regalos 3001234567")));

        SolicitudAlProveedor solicitud = SolicitudAlProveedor.minimizar(consulta);

        assertThat(solicitud.candidatas()).containsExactly(new CategoriaCandidata(id, "Regalos [teléfono]"));
    }

    @ParameterizedTest
    @CsvSource({"45321.50, 45000", "1234567.00, 1200000", "999.99, 1000", "8750, 8800", "12, 12", "0.57, 0.57"})
    void aproxima_el_importe_a_dos_cifras_significativas(String exacto, String aproximado) {
        assertThat(SolicitudAlProveedor.aproximar(new BigDecimal(exacto))).isEqualByComparingTo(aproximado);
    }

    @Test
    void rechaza_solicitudes_con_texto_sin_depurar_o_sin_candidatas() {
        assertThatThrownBy(() -> new SolicitudAlProveedor("Pago a juan@mail.com", null, TipoDeMovimiento.GASTO,
                BigDecimal.TEN, List.of(salud))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new SolicitudAlProveedor("Pago", "Tienda 3001234567", TipoDeMovimiento.GASTO,
                BigDecimal.TEN, List.of(salud))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new SolicitudAlProveedor("Pago", null, TipoDeMovimiento.GASTO,
                BigDecimal.TEN, List.of())).isInstanceOf(IllegalArgumentException.class);
    }
}
