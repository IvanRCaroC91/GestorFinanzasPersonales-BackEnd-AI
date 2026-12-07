package com.smartkash.finanzas.movimientos.adaptadores.persistencia;

import com.smartkash.finanzas.EnParalelo;
import com.smartkash.finanzas.PruebaConContenedores;
import com.smartkash.finanzas.movimientos.aplicacion.CambiosDeMovimiento;
import com.smartkash.finanzas.movimientos.aplicacion.EditarMovimiento;
import com.smartkash.finanzas.movimientos.aplicacion.NuevaLinea;
import com.smartkash.finanzas.movimientos.aplicacion.NuevoGasto;
import com.smartkash.finanzas.movimientos.aplicacion.RegistrarMovimiento;
import com.smartkash.finanzas.movimientos.dominio.Comercio;
import com.smartkash.finanzas.movimientos.dominio.ConflictoDeMovimiento;
import com.smartkash.finanzas.movimientos.dominio.EstadoDeMovimiento;
import com.smartkash.finanzas.movimientos.dominio.LineaDeGasto;
import com.smartkash.finanzas.movimientos.dominio.Movimiento;
import com.smartkash.finanzas.movimientos.dominio.MovimientoNoEncontrado;
import com.smartkash.finanzas.movimientos.dominio.TipoDeMovimiento;
import com.smartkash.finanzas.movimientos.puertos.FiltroDeMovimientos;
import com.smartkash.finanzas.movimientos.puertos.PaginaDeMovimientos;
import com.smartkash.finanzas.movimientos.puertos.RepositorioComercios;
import com.smartkash.finanzas.movimientos.puertos.RepositorioMovimientos;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Pruebas del adaptador JPA de movimientos contra PostgreSQL real: gasto con sus líneas,
 * filtros y paginación, aislamiento por propietario y creación simultánea de un comercio.
 */
@SpringBootTest
class RepositorioMovimientosJpaTest extends PruebaConContenedores {

    private static final LocalDate DIA_1 = LocalDate.of(2026, 11, 1);
    private static final LocalDate DIA_2 = LocalDate.of(2026, 11, 2);
    private static final LocalDate DIA_3 = LocalDate.of(2026, 11, 3);
    private static final Instant AHORA = Instant.parse("2026-11-03T15:00:00.123456Z");
    private static final int HILOS = 8;

    @Autowired
    private RepositorioMovimientos repositorio;

    @Autowired
    private RepositorioComercios comercios;

    @Autowired
    private RegistrarMovimiento registrar;

    @Autowired
    private EditarMovimiento editar;

    @Autowired
    private JdbcTemplate jdbc;

    // ---------- Guardar y releer ----------

    @Test
    void un_gasto_se_guarda_y_se_relee_con_sus_lineas_en_orden() {
        UUID usuario = UUID.randomUUID();
        UUID mercado = categoria(usuario, "GASTO");
        UUID aseo = categoria(usuario, "GASTO");
        Comercio exito = comercios.guardar(usuario, new Comercio(UUID.randomUUID(), "Éxito", mercado, 0L));
        Movimiento gasto = Movimiento.gasto(UUID.randomUUID(), DIA_1, exito, "Compra semanal", "Con descuento",
                List.of(linea(1, "Arroz", "2.5", "8500", mercado), linea(2, "Jabón", "1", "12000.50", aseo)), AHORA);

        assertThat(repositorio.guardar(usuario, gasto)).isEqualTo(gasto);

        Movimiento releido = repositorio.buscar(usuario, gasto.id()).orElseThrow();
        assertThat(releido).isEqualTo(gasto);
        assertThat(releido.comercio()).isEqualTo("Éxito");
        assertThat(releido.lineas()).extracting(LineaDeGasto::descripcion).containsExactly("Arroz", "Jabón");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM lineas_movimiento WHERE movimiento_id = ? AND usuario_ref = ?",
                Integer.class, gasto.id(), usuario)).isEqualTo(2);
    }

    @Test
    void un_ingreso_se_guarda_y_se_relee_sin_lineas() {
        UUID usuario = UUID.randomUUID();
        Movimiento ingreso = ingreso(usuario, DIA_1);

        assertThat(repositorio.buscar(usuario, ingreso.id())).contains(ingreso);
    }

    @Test
    void el_instante_de_registro_se_guarda_con_precision_de_microsegundos() {
        UUID usuario = UUID.randomUUID();
        Movimiento conNanos = Movimiento.ingreso(UUID.randomUUID(), BigDecimal.TEN, DIA_1, categoria(usuario, "INGRESO"),
                "Salario", null, Instant.parse("2026-11-03T15:00:00.123456789Z"));

        Movimiento guardado = repositorio.guardar(usuario, conNanos);

        assertThat(guardado.creadoEn()).isEqualTo(Instant.parse("2026-11-03T15:00:00.123456Z"));
        assertThat(repositorio.buscar(usuario, conNanos.id())).contains(guardado);
    }

    // ---------- Búsqueda ----------

    @Test
    void buscar_ordena_del_mas_reciente_al_mas_antiguo_y_pagina() {
        UUID usuario = UUID.randomUUID();
        Movimiento primero = ingreso(usuario, DIA_1);
        Movimiento tercero = ingreso(usuario, DIA_3);
        Movimiento segundo = ingreso(usuario, DIA_2);
        ingreso(UUID.randomUUID(), DIA_2);

        PaginaDeMovimientos pagina0 = repositorio.buscar(usuario, sinFiltro(), 0, 2);
        PaginaDeMovimientos pagina1 = repositorio.buscar(usuario, sinFiltro(), 1, 2);

        assertThat(pagina0.contenido()).containsExactly(tercero, segundo);
        assertThat(pagina1.contenido()).containsExactly(primero);
        assertThat(pagina0.totalElementos()).isEqualTo(3);
        assertThat(pagina0.totalPaginas()).isEqualTo(2);
    }

    @Test
    void buscar_filtra_por_rango_de_fechas_y_tipo() {
        UUID usuario = UUID.randomUUID();
        ingreso(usuario, DIA_1);
        Movimiento ingresoDia2 = ingreso(usuario, DIA_2);
        Movimiento gastoDia2 = gasto(usuario, DIA_2);
        ingreso(usuario, DIA_3);

        assertThat(repositorio.buscar(usuario, new FiltroDeMovimientos(DIA_2, DIA_2, null, null, null), 0, 20)
                .contenido()).containsExactlyInAnyOrder(ingresoDia2, gastoDia2);
        assertThat(repositorio.buscar(usuario, new FiltroDeMovimientos(DIA_2, DIA_3, TipoDeMovimiento.GASTO, null, null), 0, 20)
                .contenido()).containsExactly(gastoDia2);
    }

    @Test
    void buscar_por_categoria_encuentra_ingresos_y_gastos_con_alguna_linea_de_esa_categoria() {
        UUID usuario = UUID.randomUUID();
        UUID mercado = categoria(usuario, "GASTO");
        UUID aseo = categoria(usuario, "GASTO");
        Comercio exito = comercios.guardar(usuario, new Comercio(UUID.randomUUID(), "Éxito", mercado, 0L));
        Movimiento mixto = repositorio.guardar(usuario, Movimiento.gasto(UUID.randomUUID(), DIA_1, exito, null, null,
                List.of(linea(1, "Arroz", "1", "10", mercado), linea(2, "Jabón", "1", "5", aseo)), AHORA));
        repositorio.guardar(usuario, Movimiento.gasto(UUID.randomUUID(), DIA_1, exito, null, null,
                List.of(linea(1, "Pan", "1", "3", mercado)), AHORA));
        Movimiento salario = ingreso(usuario, DIA_1);

        assertThat(repositorio.buscar(usuario, new FiltroDeMovimientos(null, null, null, aseo, null), 0, 20)
                .contenido()).containsExactly(mixto);
        assertThat(repositorio.buscar(usuario, new FiltroDeMovimientos(null, null, null, salario.categoriaId(), null), 0, 20)
                .contenido()).containsExactly(salario);
    }

    @Test
    void buscar_por_comercio_devuelve_solo_sus_gastos() {
        UUID usuario = UUID.randomUUID();
        Movimiento enExito = gasto(usuario, DIA_1);
        gasto(usuario, DIA_1);
        ingreso(usuario, DIA_1);

        assertThat(repositorio.buscar(usuario, new FiltroDeMovimientos(null, null, null, null, enExito.comercioId()), 0, 20)
                .contenido()).containsExactly(enExito);
    }

    // ---------- Eliminar y aislamiento ----------

    @Test
    void eliminar_borra_el_gasto_con_sus_lineas_y_devuelve_si_existia() {
        UUID usuario = UUID.randomUUID();
        Movimiento gasto = gasto(usuario, DIA_1);

        assertThat(repositorio.eliminar(usuario, gasto.id())).isTrue();
        assertThat(repositorio.eliminar(usuario, gasto.id())).isFalse();
        assertThat(repositorio.buscar(usuario, gasto.id())).isEmpty();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM lineas_movimiento WHERE movimiento_id = ?",
                Integer.class, gasto.id())).isZero();
    }

    @Test
    void un_movimiento_ajeno_no_se_encuentra_ni_se_lista_ni_se_elimina() {
        UUID dueno = UUID.randomUUID();
        UUID intruso = UUID.randomUUID();
        Movimiento ajeno = gasto(dueno, DIA_1);

        assertThat(repositorio.buscar(intruso, ajeno.id())).isEmpty();
        assertThat(repositorio.buscar(intruso, sinFiltro(), 0, 20).totalElementos()).isZero();
        assertThat(repositorio.buscar(intruso, new FiltroDeMovimientos(null, null, null, null, ajeno.comercioId()), 0, 20)
                .contenido()).isEmpty();
        assertThat(repositorio.eliminar(intruso, ajeno.id())).isFalse();
        assertThat(repositorio.buscar(dueno, ajeno.id())).isPresent();
    }

    // ---------- Actualizar ----------

    @Test
    void actualizar_cambia_la_cabecera_sustituye_las_lineas_y_sube_la_version() {
        UUID usuario = UUID.randomUUID();
        Movimiento gasto = gasto(usuario, DIA_1);
        UUID aseo = categoria(usuario, "GASTO");
        Comercio d1 = comercios.guardar(usuario, new Comercio(UUID.randomUUID(), "D1", aseo, 0L));
        Movimiento cambiado = gasto.conDatosDeGasto(DIA_2, d1, "Compra corregida", "Nota", List.of(
                linea(1, "Jabón", "1", "30", aseo), linea(2, "Crema", "2", "15.50", aseo)));

        Movimiento guardado = repositorio.actualizar(usuario, cambiado);

        assertThat(guardado.version()).isEqualTo(1L);
        assertThat(guardado.importe()).isEqualTo(new BigDecimal("45.50"));
        assertThat(guardado.comercio()).isEqualTo("D1");
        assertThat(repositorio.buscar(usuario, gasto.id())).contains(guardado);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM lineas_movimiento WHERE movimiento_id = ?",
                Integer.class, gasto.id())).isEqualTo(2);
        assertThat(jdbc.queryForObject("SELECT actualizado_en > creado_en FROM movimientos WHERE id = ?",
                Boolean.class, gasto.id())).isTrue();
    }

    @Test
    void anular_guarda_el_estado_y_el_motivo_y_conserva_las_lineas() {
        UUID usuario = UUID.randomUUID();
        Movimiento gasto = gasto(usuario, DIA_1);

        Movimiento anulado = repositorio.actualizar(usuario, gasto.anulado("Duplicado"));

        assertThat(anulado.estado()).isEqualTo(EstadoDeMovimiento.ANULADO);
        assertThat(anulado.motivoAnulacion()).isEqualTo("Duplicado");
        assertThat(anulado.lineas()).isEqualTo(gasto.lineas());
        assertThat(repositorio.buscar(usuario, gasto.id())).contains(anulado);
        assertThat(jdbc.queryForObject("SELECT motivo_anulacion FROM movimientos WHERE id = ?",
                String.class, gasto.id())).isEqualTo("Duplicado");
    }

    @Test
    void una_version_desactualizada_se_traduce_a_conflicto() {
        UUID usuario = UUID.randomUUID();
        Movimiento leido = ingreso(usuario, DIA_1);
        repositorio.actualizar(usuario, leido.anulado("Primero"));

        assertThatThrownBy(() -> repositorio.actualizar(usuario, leido.anulado("Segundo")))
                .isInstanceOfSatisfying(ConflictoDeMovimiento.class, conflicto -> {
                    assertThat(conflicto.motivo()).isEqualTo(ConflictoDeMovimiento.Motivo.VERSION_DESACTUALIZADA);
                    assertThat(conflicto.getCause()).isInstanceOf(OptimisticLockingFailureException.class);
                });
        assertThat(repositorio.buscar(usuario, leido.id()).orElseThrow().motivoAnulacion()).isEqualTo("Primero");
    }

    @Test
    void un_movimiento_ajeno_no_se_actualiza() {
        UUID dueno = UUID.randomUUID();
        Movimiento ajeno = ingreso(dueno, DIA_1);

        assertThatThrownBy(() -> repositorio.actualizar(UUID.randomUUID(), ajeno.anulado("Intruso")))
                .isInstanceOf(MovimientoNoEncontrado.class);
        assertThat(repositorio.buscar(dueno, ajeno.id())).contains(ajeno);
    }

    @Test
    void ediciones_simultaneas_con_la_misma_version_dejan_pasar_solo_una() {
        UUID usuario = UUID.randomUUID();
        Movimiento ingreso = ingreso(usuario, DIA_1);

        EnParalelo.Resultado resultado = EnParalelo.ejecutar(HILOS, () -> editar.editar(usuario, ingreso.id(),
                new CambiosDeMovimiento(new BigDecimal("200"), null, null, null, null, null, null, 0L)));

        assertThat(resultado.exitos()).isEqualTo(1);
        assertThat(resultado.errores()).hasSize(HILOS - 1).allSatisfy(error ->
                assertThat(error).isInstanceOfSatisfying(ConflictoDeMovimiento.class, conflicto ->
                        assertThat(conflicto.motivo()).isEqualTo(ConflictoDeMovimiento.Motivo.VERSION_DESACTUALIZADA)));
        assertThat(repositorio.buscar(usuario, ingreso.id()).orElseThrow().version()).isEqualTo(1L);
    }

    // ---------- Comercio creado a la vez ----------

    @Test
    void gastos_simultaneos_en_un_comercio_nuevo_crean_un_solo_comercio() {
        UUID usuario = UUID.randomUUID();
        UUID mercado = categoria(usuario, "GASTO");
        LocalDate hoy = LocalDate.now(Movimiento.ZONA_CONTABLE);

        EnParalelo.Resultado resultado = EnParalelo.ejecutar(HILOS, () -> registrar.registrarGasto(usuario,
                new NuevoGasto(hoy, "Éxito", mercado, null, null,
                        List.of(new NuevaLinea("Arroz", null, new BigDecimal("1000"), null)))));

        assertThat(resultado.errores()).isEmpty();
        assertThat(resultado.exitos()).isEqualTo(HILOS);
        assertThat(comercios.listar(usuario, null)).hasSize(1);
        assertThat(jdbc.queryForObject("SELECT count(DISTINCT comercio_id) FROM movimientos WHERE usuario_ref = ?",
                Integer.class, usuario)).isEqualTo(1);
        assertThat(repositorio.buscar(usuario, sinFiltro(), 0, 20).totalElementos()).isEqualTo(HILOS);
    }

    private Movimiento ingreso(UUID usuario, LocalDate fecha) {
        return repositorio.guardar(usuario, Movimiento.ingreso(UUID.randomUUID(), new BigDecimal("100"), fecha,
                categoria(usuario, "INGRESO"), "Salario", null, AHORA));
    }

    private Movimiento gasto(UUID usuario, LocalDate fecha) {
        UUID mercado = categoria(usuario, "GASTO");
        Comercio comercio = comercios.guardar(usuario,
                new Comercio(UUID.randomUUID(), "Comercio " + UUID.randomUUID(), mercado, 0L));
        return repositorio.guardar(usuario, Movimiento.gasto(UUID.randomUUID(), fecha, comercio, null, null,
                List.of(linea(1, "Producto", "1", "50", mercado)), AHORA));
    }

    private static LineaDeGasto linea(int numero, String descripcion, String cantidad, String valor, UUID categoria) {
        return new LineaDeGasto(UUID.randomUUID(), numero, descripcion, new BigDecimal(cantidad),
                new BigDecimal(valor), categoria);
    }

    private static FiltroDeMovimientos sinFiltro() {
        return new FiltroDeMovimientos(null, null, null, null, null);
    }

    private UUID categoria(UUID usuario, String tipo) {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO categorias (id, usuario_ref, tipo, nombre) VALUES (?, ?, ?, ?)",
                id, usuario, tipo, "Categoría " + id);
        return id;
    }
}
