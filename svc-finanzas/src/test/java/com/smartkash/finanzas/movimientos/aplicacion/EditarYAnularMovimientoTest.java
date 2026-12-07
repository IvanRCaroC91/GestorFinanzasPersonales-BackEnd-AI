package com.smartkash.finanzas.movimientos.aplicacion;

import com.smartkash.finanzas.categorias.dominio.CategoriaNoEncontrada;
import com.smartkash.finanzas.categorias.dominio.TipoDeCategoria;
import com.smartkash.finanzas.movimientos.dominio.Comercio;
import com.smartkash.finanzas.movimientos.dominio.ConflictoDeMovimiento;
import com.smartkash.finanzas.movimientos.dominio.EstadoDeMovimiento;
import com.smartkash.finanzas.movimientos.dominio.LineaDeGasto;
import com.smartkash.finanzas.movimientos.dominio.Movimiento;
import com.smartkash.finanzas.movimientos.dominio.MovimientoNoEncontrado;
import com.smartkash.finanzas.movimientos.dominio.ReglaDeMovimientoIncumplida;
import com.smartkash.finanzas.movimientos.dominio.ReglaDeMovimientoIncumplida.Motivo;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Reglas de la edición y la anulación de ingresos y gastos.
 */
class EditarYAnularMovimientoTest {

    private static final Instant AHORA = Instant.parse("2026-12-06T15:00:00Z");
    private static final LocalDate HOY = LocalDate.of(2026, 12, 6);
    private static final LocalDate AYER = HOY.minusDays(1);

    private final UUID ana = UUID.randomUUID();
    private final EnMemoria.Categorias categorias = new EnMemoria.Categorias();
    private final EnMemoria.Comercios comercios = new EnMemoria.Comercios();
    private final EnMemoria.Movimientos movimientos = new EnMemoria.Movimientos();
    private final Clock reloj = Clock.fixed(AHORA, ZoneOffset.UTC);
    private final RegistrarMovimiento registrar = new RegistrarMovimiento(movimientos, comercios, categorias, reloj);
    private final EditarMovimiento editar = new EditarMovimiento(movimientos, comercios, categorias, reloj);
    private final AnularMovimiento anular = new AnularMovimiento(movimientos);

    private final UUID salario = categorias.agregar(ana, TipoDeCategoria.INGRESO, "Salario");
    private final UUID bonos = categorias.agregar(ana, TipoDeCategoria.INGRESO, "Bonos");
    private final UUID mercado = categorias.agregar(ana, TipoDeCategoria.GASTO, "Mercado");
    private final UUID aseo = categorias.agregar(ana, TipoDeCategoria.GASTO, "Aseo");

    // ---------- Editar un ingreso ----------

    @Test
    void edita_un_ingreso_y_conserva_lo_que_no_se_envia() {
        Movimiento ingreso = ingreso("50000", "Nota");

        Movimiento editado = editar.editar(ana, ingreso.id(), new CambiosDeMovimiento(
                new BigDecimal("45000"), AYER, bonos, null, null, null, null, 0L));

        assertThat(editado.importe()).isEqualTo(new BigDecimal("45000.00"));
        assertThat(editado.fecha()).isEqualTo(AYER);
        assertThat(editado.categoriaId()).isEqualTo(bonos);
        assertThat(editado.descripcion()).isEqualTo("Salario");
        assertThat(editado.notas()).isEqualTo("Nota");
        assertThat(editado.version()).isEqualTo(1L);
        assertThat(movimientos.buscar(ana, ingreso.id())).contains(editado);
    }

    @Test
    void unas_notas_en_blanco_borran_las_anteriores() {
        Movimiento ingreso = ingreso("50000", "Nota");

        Movimiento editado = editar.editar(ana, ingreso.id(), new CambiosDeMovimiento(
                null, null, null, null, null, null, "", 0L));

        assertThat(editado.notas()).isNull();
    }

    @Test
    void un_ingreso_no_admite_comercio_ni_lineas() {
        Movimiento ingreso = ingreso("50000", null);

        assertThatThrownBy(() -> editar.editar(ana, ingreso.id(), new CambiosDeMovimiento(
                null, null, null, null, "Éxito", null, null, 0L)))
                .isInstanceOfSatisfying(ReglaDeMovimientoIncumplida.class,
                        error -> assertThat(error.motivo()).isEqualTo(Motivo.CAMPOS_DE_GASTO_EN_UN_INGRESO));
    }

    @Test
    void la_categoria_del_ingreso_debe_ser_de_ingreso_y_del_usuario() {
        Movimiento ingreso = ingreso("50000", null);
        UUID ajena = categorias.agregar(UUID.randomUUID(), TipoDeCategoria.INGRESO, "Ajena");

        assertThatThrownBy(() -> editar.editar(ana, ingreso.id(), new CambiosDeMovimiento(
                null, null, mercado, null, null, null, null, 0L)))
                .isInstanceOfSatisfying(ReglaDeMovimientoIncumplida.class,
                        error -> assertThat(error.motivo()).isEqualTo(Motivo.CATEGORIA_NO_ES_DE_INGRESO));
        assertThatThrownBy(() -> editar.editar(ana, ingreso.id(), new CambiosDeMovimiento(
                null, null, ajena, null, null, null, null, 0L)))
                .isInstanceOf(CategoriaNoEncontrada.class);
    }

    @Test
    void la_fecha_nueva_no_puede_ser_futura() {
        Movimiento ingreso = ingreso("50000", null);

        assertThatThrownBy(() -> editar.editar(ana, ingreso.id(), new CambiosDeMovimiento(
                null, HOY.plusDays(1), null, null, null, null, null, 0L)))
                .isInstanceOfSatisfying(ReglaDeMovimientoIncumplida.class,
                        error -> assertThat(error.motivo()).isEqualTo(Motivo.FECHA_FUTURA));
    }

    // ---------- Editar un gasto ----------

    @Test
    void las_lineas_enviadas_sustituyen_a_las_anteriores_y_el_importe_se_recalcula() {
        Movimiento gasto = gasto("Éxito", "50000");

        Movimiento editado = editar.editar(ana, gasto.id(), new CambiosDeMovimiento(null, null, null, null, null,
                List.of(new NuevaLinea("Arroz", null, new BigDecimal("40000"), null),
                        new NuevaLinea("Jabón", new BigDecimal("2"), new BigDecimal("5000"), aseo)),
                null, 0L));

        assertThat(editado.importe()).isEqualTo(new BigDecimal("45000.00"));
        assertThat(editado.lineas()).extracting(LineaDeGasto::numero).containsExactly(1, 2);
        assertThat(editado.lineas()).extracting(LineaDeGasto::categoriaId).containsExactly(mercado, aseo);
        assertThat(editado.version()).isEqualTo(1L);
    }

    @Test
    void cambiar_a_un_comercio_existente_conserva_las_lineas_y_la_descripcion_lo_sigue() {
        Movimiento gasto = gasto("Éxito", "50000");
        Comercio d1 = comercios.agregar(ana, "D1", aseo);

        Movimiento editado = editar.editar(ana, gasto.id(), new CambiosDeMovimiento(
                null, null, null, null, "d1", null, null, 0L));

        assertThat(editado.comercioId()).isEqualTo(d1.id());
        assertThat(editado.comercio()).isEqualTo("D1");
        assertThat(editado.descripcion()).isEqualTo("D1");
        assertThat(editado.lineas()).isEqualTo(gasto.lineas());
    }

    @Test
    void un_comercio_nuevo_se_crea_con_la_categoria_de_la_primera_linea() {
        Movimiento gasto = gasto("Éxito", "50000");

        Movimiento editado = editar.editar(ana, gasto.id(), new CambiosDeMovimiento(
                null, null, null, "Compra del mes", "Ara", null, null, 0L));

        Comercio ara = comercios.buscarPorNombre(ana, "Ara").orElseThrow();
        assertThat(ara.categoriaId()).isEqualTo(mercado);
        assertThat(editado.comercioId()).isEqualTo(ara.id());
        assertThat(editado.descripcion()).isEqualTo("Compra del mes");
    }

    @Test
    void un_gasto_no_admite_importe_ni_categoria() {
        Movimiento gasto = gasto("Éxito", "50000");

        assertThatThrownBy(() -> editar.editar(ana, gasto.id(), new CambiosDeMovimiento(
                new BigDecimal("1"), null, null, null, null, null, null, 0L)))
                .isInstanceOfSatisfying(ReglaDeMovimientoIncumplida.class,
                        error -> assertThat(error.motivo()).isEqualTo(Motivo.CAMPOS_DE_INGRESO_EN_UN_GASTO));
    }

    @Test
    void una_linea_con_categoria_de_ingreso_incumple_la_regla_y_no_cambia_nada() {
        Movimiento gasto = gasto("Éxito", "50000");

        assertThatThrownBy(() -> editar.editar(ana, gasto.id(), new CambiosDeMovimiento(null, null, null, null, null,
                List.of(new NuevaLinea("Arroz", null, BigDecimal.TEN, salario)), null, 0L)))
                .isInstanceOfSatisfying(ReglaDeMovimientoIncumplida.class,
                        error -> assertThat(error.motivo()).isEqualTo(Motivo.CATEGORIA_NO_ES_DE_GASTO));
        assertThat(movimientos.buscar(ana, gasto.id())).contains(gasto);
    }

    // ---------- Versión, propiedad y estado ----------

    @Test
    void una_version_desactualizada_no_pisa_el_cambio_anterior() {
        Movimiento ingreso = ingreso("50000", null);
        editar.editar(ana, ingreso.id(), new CambiosDeMovimiento(
                new BigDecimal("45000"), null, null, null, null, null, null, 0L));

        assertThatThrownBy(() -> editar.editar(ana, ingreso.id(), new CambiosDeMovimiento(
                new BigDecimal("1000"), null, null, null, null, null, null, 0L)))
                .isInstanceOfSatisfying(ConflictoDeMovimiento.class,
                        error -> assertThat(error.motivo()).isEqualTo(ConflictoDeMovimiento.Motivo.VERSION_DESACTUALIZADA));
        assertThat(movimientos.buscar(ana, ingreso.id()).orElseThrow().importe())
                .isEqualTo(new BigDecimal("45000.00"));
    }

    @Test
    void el_movimiento_de_otro_usuario_no_se_encuentra() {
        Movimiento ingreso = ingreso("50000", null);
        UUID luis = UUID.randomUUID();

        assertThatThrownBy(() -> editar.editar(luis, ingreso.id(), new CambiosDeMovimiento(
                BigDecimal.ONE, null, null, null, null, null, null, 0L)))
                .isInstanceOf(MovimientoNoEncontrado.class);
        assertThatThrownBy(() -> anular.anular(luis, ingreso.id(), "Error"))
                .isInstanceOf(MovimientoNoEncontrado.class);
        assertThat(movimientos.buscar(ana, ingreso.id())).contains(ingreso);
    }

    // ---------- Anular ----------

    @Test
    void anula_con_motivo_y_sube_la_version() {
        Movimiento gasto = gasto("Éxito", "10000");

        Movimiento anulado = anular.anular(ana, gasto.id(), "Lo registré dos veces");

        assertThat(anulado.estado()).isEqualTo(EstadoDeMovimiento.ANULADO);
        assertThat(anulado.motivoAnulacion()).isEqualTo("Lo registré dos veces");
        assertThat(anulado.version()).isEqualTo(1L);
        assertThat(movimientos.buscar(ana, gasto.id())).contains(anulado);
    }

    @Test
    void no_se_anula_dos_veces_ni_se_edita_un_anulado() {
        Movimiento gasto = gasto("Éxito", "10000");
        anular.anular(ana, gasto.id(), "Error");

        assertThatThrownBy(() -> anular.anular(ana, gasto.id(), "Otra vez"))
                .isInstanceOfSatisfying(ConflictoDeMovimiento.class,
                        error -> assertThat(error.motivo()).isEqualTo(ConflictoDeMovimiento.Motivo.YA_ANULADO));
        assertThatThrownBy(() -> editar.editar(ana, gasto.id(), new CambiosDeMovimiento(
                null, null, null, "Otra", null, null, null, 1L)))
                .isInstanceOfSatisfying(ConflictoDeMovimiento.class,
                        error -> assertThat(error.motivo()).isEqualTo(ConflictoDeMovimiento.Motivo.MOVIMIENTO_ANULADO));
    }

    private Movimiento ingreso(String importe, String notas) {
        return registrar.registrarIngreso(ana, new NuevoIngreso(new BigDecimal(importe), HOY, salario, "Salario", notas));
    }

    private Movimiento gasto(String comercio, String valor) {
        return registrar.registrarGasto(ana, new NuevoGasto(HOY, comercio, mercado, null, null,
                List.of(new NuevaLinea("Arroz", null, new BigDecimal(valor), null))));
    }
}
