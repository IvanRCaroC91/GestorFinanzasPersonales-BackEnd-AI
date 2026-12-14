package com.smartkash.asistente.clasificacion.adaptadores.ia;

import com.smartkash.asistente.clasificacion.dominio.CategoriaCandidata;
import com.smartkash.asistente.clasificacion.dominio.ConsultaDeClasificacion;
import com.smartkash.asistente.clasificacion.dominio.SolicitudAlProveedor;
import com.smartkash.asistente.clasificacion.dominio.TipoDeMovimiento;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class ProveedorSimuladoTest {

    private final ProveedorSimulado proveedor = new ProveedorSimulado();

    @Test
    void clasifica_por_terminos_relacionados_con_la_categoria() {
        UUID transporte = UUID.randomUUID();
        SolicitudAlProveedor solicitud = SolicitudAlProveedor.minimizar(new ConsultaDeClasificacion(
                "Uber al aeropuerto", null, new BigDecimal("18500"), TipoDeMovimiento.GASTO,
                List.of(new CategoriaCandidata(transporte, "Transporte"),
                        new CategoriaCandidata(UUID.randomUUID(), "Mercado"))));

        var resultado = proveedor.clasificar(solicitud);

        assertThat(resultado).isPresent();
        assertThat(resultado.orElseThrow().categoriaId()).isEqualTo(transporte);
        assertThat(resultado.orElseThrow().confianza()).isEqualByComparingTo("0.55");
    }

    @Test
    void compara_sin_distinguir_tildes_y_es_determinista() {
        UUID cafe = UUID.randomUUID();
        SolicitudAlProveedor solicitud = SolicitudAlProveedor.minimizar(new ConsultaDeClasificacion(
                "Cafe de la manana", null, BigDecimal.TEN, TipoDeMovimiento.GASTO,
                List.of(new CategoriaCandidata(cafe, "Café"))));

        var primera = proveedor.clasificar(solicitud);
        var segunda = proveedor.clasificar(solicitud);

        assertThat(primera).isEqualTo(segunda);
        assertThat(primera.orElseThrow().categoriaId()).isEqualTo(cafe);
    }

    @Test
    void no_inventa_una_categoria_si_no_hay_coincidencias() {
        SolicitudAlProveedor solicitud = SolicitudAlProveedor.minimizar(new ConsultaDeClasificacion(
                "Regalo", null, BigDecimal.TEN, TipoDeMovimiento.GASTO,
                List.of(new CategoriaCandidata(UUID.randomUUID(), "Transporte"))));

        assertThat(proveedor.clasificar(solicitud)).isEmpty();
    }
}
