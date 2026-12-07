package com.smartkash.finanzas.sugerencias.adaptadores.ia;

import com.smartkash.finanzas.sugerencias.dominio.CategoriaCandidata;
import com.smartkash.finanzas.sugerencias.dominio.ConsultaDeSugerencia;
import com.smartkash.finanzas.sugerencias.dominio.RespuestaDelProveedor;
import com.smartkash.finanzas.sugerencias.dominio.SolicitudAlProveedor;
import com.smartkash.finanzas.sugerencias.dominio.TipoDeMovimiento;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * El proveedor simulado elige entre las candidatas por coincidencia de palabras, siempre igual
 * para la misma entrada.
 */
class ProveedorSimuladoTest {

    private final ProveedorSimulado proveedor = new ProveedorSimulado();

    private final CategoriaCandidata salud = new CategoriaCandidata(UUID.randomUUID(), "Salud");
    private final CategoriaCandidata transporte = new CategoriaCandidata(UUID.randomUUID(), "Transporte");
    private final CategoriaCandidata mercado = new CategoriaCandidata(UUID.randomUUID(), "Mercado");
    private final CategoriaCandidata cafeteria = new CategoriaCandidata(UUID.randomUUID(), "Cafetería");
    private final List<CategoriaCandidata> candidatas = List.of(salud, transporte, mercado, cafeteria);

    @Test
    void una_palabra_del_nombre_de_la_categoria_en_el_comercio_da_confianza_de_setenta() {
        Optional<RespuestaDelProveedor> respuesta = proveedor.sugerir(solicitud("Medicamentos", "Droguería La Salud"));

        assertThat(respuesta).contains(new RespuestaDelProveedor(salud.id(), new BigDecimal("0.70")));
    }

    @Test
    void una_palabra_relacionada_da_una_confianza_menor_que_la_coincidencia_directa() {
        Optional<RespuestaDelProveedor> respuesta = proveedor.sugerir(solicitud("Viaje al trabajo", "Uber"));

        assertThat(respuesta).contains(new RespuestaDelProveedor(transporte.id(), new BigDecimal("0.55")));
    }

    @Test
    void la_coincidencia_no_distingue_tildes_ni_mayusculas() {
        Optional<RespuestaDelProveedor> respuesta = proveedor.sugerir(solicitud("CAFETERIA del centro", null));

        assertThat(respuesta).map(RespuestaDelProveedor::categoriaId).contains(cafeteria.id());
    }

    @Test
    void la_coincidencia_admite_plurales_y_derivados() {
        Optional<RespuestaDelProveedor> respuesta = proveedor.sugerir(solicitud("Mercados de la semana", null));

        assertThat(respuesta).map(RespuestaDelProveedor::categoriaId).contains(mercado.id());
    }

    @Test
    void varias_coincidencias_suben_la_confianza_sin_pasar_de_noventa_y_cinco() {
        CategoriaCandidata comidaRapida = new CategoriaCandidata(UUID.randomUUID(), "Comida rápida");
        SolicitudAlProveedor solicitud = SolicitudAlProveedor.minimizar(
                consulta("Comida rapida y comidas rapidas", "Comidas rápidas El Corral"), List.of(comidaRapida));

        Optional<RespuestaDelProveedor> respuesta = proveedor.sugerir(solicitud);

        assertThat(respuesta).map(RespuestaDelProveedor::confianza).contains(new BigDecimal("0.95"));
    }

    @Test
    void sin_coincidencias_no_responde() {
        assertThat(proveedor.sugerir(solicitud("Pago varios", "Almacén XYZ"))).isEmpty();
    }

    @Test
    void las_marcas_del_depurador_no_cuentan_como_palabras() {
        CategoriaCandidata correo = new CategoriaCandidata(UUID.randomUUID(), "Correo");
        SolicitudAlProveedor solicitud = SolicitudAlProveedor.minimizar(
                consulta("Pago a juan@mail.com", null), List.of(correo));

        assertThat(proveedor.sugerir(solicitud)).isEmpty();
    }

    @Test
    void ante_un_empate_elige_siempre_la_misma_categoria() {
        CategoriaCandidata hogarB = new CategoriaCandidata(UUID.randomUUID(), "Hogar B");
        CategoriaCandidata hogarA = new CategoriaCandidata(UUID.randomUUID(), "Hogar A");
        SolicitudAlProveedor primera = SolicitudAlProveedor.minimizar(consulta("Cosas del hogar", null),
                List.of(hogarB, hogarA));
        SolicitudAlProveedor alReves = SolicitudAlProveedor.minimizar(consulta("Cosas del hogar", null),
                List.of(hogarA, hogarB));

        assertThat(proveedor.sugerir(primera)).map(RespuestaDelProveedor::categoriaId).contains(hogarA.id());
        assertThat(proveedor.sugerir(alReves)).map(RespuestaDelProveedor::categoriaId).contains(hogarA.id());
    }

    private SolicitudAlProveedor solicitud(String descripcion, String comercio) {
        return SolicitudAlProveedor.minimizar(consulta(descripcion, comercio), candidatas);
    }

    private static ConsultaDeSugerencia consulta(String descripcion, String comercio) {
        return new ConsultaDeSugerencia(descripcion, comercio, null, new BigDecimal("25000"), TipoDeMovimiento.GASTO);
    }
}
