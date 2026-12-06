package com.smartkash.finanzas.movimientos.aplicacion;

import com.smartkash.finanzas.categorias.dominio.CategoriaNoEncontrada;
import com.smartkash.finanzas.categorias.dominio.TipoDeCategoria;
import com.smartkash.finanzas.movimientos.dominio.Comercio;
import com.smartkash.finanzas.movimientos.dominio.ComercioNoEncontrado;
import com.smartkash.finanzas.movimientos.dominio.ConflictoDeComercio;
import com.smartkash.finanzas.movimientos.dominio.LineaDeGasto;
import com.smartkash.finanzas.movimientos.dominio.Movimiento;
import com.smartkash.finanzas.movimientos.dominio.MovimientoNoEncontrado;
import com.smartkash.finanzas.movimientos.dominio.ReglaDeMovimientoIncumplida;
import com.smartkash.finanzas.movimientos.puertos.FiltroDeMovimientos;
import com.smartkash.finanzas.movimientos.puertos.PaginaDeMovimientos;
import com.smartkash.finanzas.movimientos.puertos.TotalDelMes;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Casos de uso de consulta y eliminación de movimientos, y de comercios.
 */
class ConsultasYComerciosTest {

    private static final LocalDate FECHA = LocalDate.of(2026, 12, 1);
    private static final Instant AHORA = Instant.parse("2026-12-06T15:00:00Z");

    private final UUID ana = UUID.randomUUID();
    private final UUID luis = UUID.randomUUID();
    private final EnMemoria.Categorias categorias = new EnMemoria.Categorias();
    private final EnMemoria.Comercios comercios = new EnMemoria.Comercios();
    private final EnMemoria.Movimientos movimientos = new EnMemoria.Movimientos();
    private final UUID salario = categorias.agregar(ana, TipoDeCategoria.INGRESO, "Salario");
    private final UUID mercado = categorias.agregar(ana, TipoDeCategoria.GASTO, "Mercado");
    private final UUID aseo = categorias.agregar(ana, TipoDeCategoria.GASTO, "Aseo");

    // ---------- Consultar, buscar y eliminar ----------

    @Test
    void consultar_devuelve_el_propio_y_no_encuentra_el_ajeno() {
        Movimiento propio = movimientos.agregar(ana, ingreso());
        Movimiento ajeno = movimientos.agregar(luis, ingreso());
        ConsultarMovimiento consultar = new ConsultarMovimiento(movimientos);

        assertThat(consultar.consultar(ana, propio.id())).isEqualTo(propio);
        assertThatThrownBy(() -> consultar.consultar(ana, ajeno.id())).isInstanceOf(MovimientoNoEncontrado.class);
    }

    @Test
    void buscar_pasa_el_filtro_y_pagina_solo_lo_propio() {
        movimientos.agregar(ana, ingreso());
        movimientos.agregar(ana, ingreso());
        movimientos.agregar(luis, ingreso());
        FiltroDeMovimientos filtro = new FiltroDeMovimientos(FECHA, FECHA, null, null, null);

        PaginaDeMovimientos pagina = new BuscarMovimientos(movimientos).buscar(ana, filtro, 0, 1);

        assertThat(pagina.contenido()).hasSize(1);
        assertThat(pagina.totalElementos()).isEqualTo(2);
        assertThat(pagina.totalPaginas()).isEqualTo(2);
        assertThat(movimientos.ultimoFiltro).isEqualTo(filtro);
    }

    @Test
    void buscar_con_desde_posterior_a_hasta_incumple_la_regla() {
        FiltroDeMovimientos alReves = new FiltroDeMovimientos(FECHA, FECHA.minusDays(1), null, null, null);

        assertThatThrownBy(() -> new BuscarMovimientos(movimientos).buscar(ana, alReves, 0, 20))
                .isInstanceOfSatisfying(ReglaDeMovimientoIncumplida.class, error -> assertThat(error.motivo())
                        .isEqualTo(ReglaDeMovimientoIncumplida.Motivo.RANGO_DE_FECHAS_INVALIDO));
    }

    @Test
    void eliminar_borra_el_propio_y_un_ajeno_no_se_encuentra() {
        Movimiento propio = movimientos.agregar(ana, ingreso());
        Movimiento ajeno = movimientos.agregar(luis, ingreso());
        EliminarMovimiento eliminar = new EliminarMovimiento(movimientos);

        eliminar.eliminar(ana, propio.id());

        assertThat(movimientos.cantidad(ana)).isZero();
        assertThatThrownBy(() -> eliminar.eliminar(ana, ajeno.id())).isInstanceOf(MovimientoNoEncontrado.class);
        assertThat(movimientos.cantidad(luis)).isEqualTo(1);
    }

    // ---------- Comercios ----------

    @Test
    void lista_los_comercios_propios_ordenados_por_nombre_y_filtrados_por_texto() {
        comercios.agregar(ana, "éxito", mercado);
        comercios.agregar(ana, "D1", mercado);
        comercios.agregar(ana, "Ara", mercado);
        comercios.agregar(luis, "Carulla", UUID.randomUUID());
        ConsultarComercios consultar = new ConsultarComercios(comercios);

        assertThat(consultar.consultar(ana, null)).extracting(Comercio::nombre).containsExactly("Ara", "D1", "éxito");
        assertThat(consultar.consultar(ana, "  ÉXI ")).extracting(Comercio::nombre).containsExactly("éxito");
    }

    @Test
    void con_mes_cada_comercio_lleva_su_gasto_y_sus_compras_del_mes() {
        Comercio exito = comercios.agregar(ana, "Éxito", mercado);
        comercios.agregar(ana, "D1", mercado);
        movimientos.agregar(ana, gastoEn(exito, LocalDate.of(2026, 11, 1), "1000"));
        movimientos.agregar(ana, gastoEn(exito, LocalDate.of(2026, 11, 30), "500.50"));
        movimientos.agregar(ana, gastoEn(exito, LocalDate.of(2026, 12, 1), "9000"));
        movimientos.agregar(luis, gastoEn(comercios.agregar(luis, "Éxito", aseo), LocalDate.of(2026, 11, 5), "7"));
        ConsultarComerciosDelMes consultar = new ConsultarComerciosDelMes(comercios, movimientos);

        List<ComercioDelMes> resultado = consultar.consultar(ana, null, YearMonth.of(2026, 11));

        assertThat(resultado).extracting(c -> c.comercio().nombre()).containsExactly("D1", "Éxito");
        assertThat(resultado.get(0).delMes()).isEqualTo(TotalDelMes.CERO);
        assertThat(resultado.get(1).delMes()).isEqualTo(new TotalDelMes(new BigDecimal("1500.50"), 2));
        assertThat(consultar.consultar(ana, "d1", YearMonth.of(2026, 11)))
                .extracting(c -> c.comercio().nombre()).containsExactly("D1");
    }

    @Test
    void cambia_la_categoria_por_defecto_del_comercio() {
        Comercio exito = comercios.agregar(ana, "Éxito", mercado);

        Comercio cambiado = cambiar().cambiar(ana, exito.id(), aseo, 0L);

        assertThat(cambiado.categoriaId()).isEqualTo(aseo);
        assertThat(cambiado.version()).isEqualTo(1L);
    }

    @Test
    void la_misma_categoria_no_sube_la_version() {
        Comercio exito = comercios.agregar(ana, "Éxito", mercado);

        assertThat(cambiar().cambiar(ana, exito.id(), mercado, 0L)).isEqualTo(exito);
    }

    @Test
    void cambiar_la_categoria_valida_version_dueno_y_tipo() {
        Comercio exito = comercios.agregar(ana, "Éxito", mercado);
        Comercio deLuis = comercios.agregar(luis, "Ara", UUID.randomUUID());
        UUID ajena = categorias.agregar(luis, TipoDeCategoria.GASTO, "Ropa");

        assertThatThrownBy(() -> cambiar().cambiar(ana, exito.id(), aseo, 3L))
                .isInstanceOfSatisfying(ConflictoDeComercio.class, error -> assertThat(error.motivo())
                        .isEqualTo(ConflictoDeComercio.Motivo.VERSION_DESACTUALIZADA));
        assertThatThrownBy(() -> cambiar().cambiar(ana, deLuis.id(), aseo, 0L)).isInstanceOf(ComercioNoEncontrado.class);
        assertThatThrownBy(() -> cambiar().cambiar(ana, exito.id(), ajena, 0L)).isInstanceOf(CategoriaNoEncontrada.class);
        assertThatThrownBy(() -> cambiar().cambiar(ana, exito.id(), salario, 0L))
                .isInstanceOfSatisfying(ReglaDeMovimientoIncumplida.class, error -> assertThat(error.motivo())
                        .isEqualTo(ReglaDeMovimientoIncumplida.Motivo.CATEGORIA_NO_ES_DE_GASTO));
        assertThat(comercios.buscar(ana, exito.id()).orElseThrow().categoriaId()).isEqualTo(mercado);
    }

    private CambiarCategoriaDeComercio cambiar() {
        return new CambiarCategoriaDeComercio(comercios, categorias);
    }

    private Movimiento ingreso() {
        return Movimiento.ingreso(UUID.randomUUID(), BigDecimal.TEN, FECHA, salario, "Salario", null, AHORA);
    }

    private static Movimiento gastoEn(Comercio comercio, LocalDate fecha, String valor) {
        return Movimiento.gasto(UUID.randomUUID(), fecha, comercio, null, null,
                List.of(new LineaDeGasto(UUID.randomUUID(), 1, "Producto", BigDecimal.ONE, new BigDecimal(valor),
                        comercio.categoriaId())), AHORA);
    }
}
