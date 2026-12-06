package com.smartkash.finanzas.movimientos.aplicacion;

import com.smartkash.finanzas.categorias.dominio.CategoriaNoEncontrada;
import com.smartkash.finanzas.categorias.dominio.TipoDeCategoria;
import com.smartkash.finanzas.movimientos.dominio.Comercio;
import com.smartkash.finanzas.movimientos.dominio.LineaDeGasto;
import com.smartkash.finanzas.movimientos.dominio.Movimiento;
import com.smartkash.finanzas.movimientos.dominio.ReglaDeMovimientoIncumplida;
import com.smartkash.finanzas.movimientos.dominio.ReglaDeMovimientoIncumplida.Motivo;
import com.smartkash.finanzas.movimientos.dominio.TipoDeMovimiento;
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
 * Reglas del registro de ingresos y gastos.
 */
class RegistrarMovimientoTest {

    /** 6 de diciembre de 2026 a las 02:00 UTC: en Bogotá todavía es el día 5. */
    private static final Instant AHORA = Instant.parse("2026-12-06T02:00:00Z");
    private static final LocalDate HOY_EN_BOGOTA = LocalDate.of(2026, 12, 5);

    private final UUID ana = UUID.randomUUID();
    private final EnMemoria.Categorias categorias = new EnMemoria.Categorias();
    private final EnMemoria.Comercios comercios = new EnMemoria.Comercios();
    private final EnMemoria.Movimientos movimientos = new EnMemoria.Movimientos();
    private final RegistrarMovimiento registrar = new RegistrarMovimiento(
            movimientos, comercios, categorias, Clock.fixed(AHORA, ZoneOffset.UTC));

    private final UUID salario = categorias.agregar(ana, TipoDeCategoria.INGRESO, "Salario");
    private final UUID mercado = categorias.agregar(ana, TipoDeCategoria.GASTO, "Mercado");
    private final UUID aseo = categorias.agregar(ana, TipoDeCategoria.GASTO, "Aseo");

    // ---------- Ingreso ----------

    @Test
    void registra_un_ingreso_con_su_categoria() {
        Movimiento ingreso = registrar.registrarIngreso(ana,
                new NuevoIngreso(new BigDecimal("4500000"), HOY_EN_BOGOTA, salario, "Salario", null));

        assertThat(ingreso.tipo()).isEqualTo(TipoDeMovimiento.INGRESO);
        assertThat(ingreso.creadoEn()).isEqualTo(AHORA);
        assertThat(movimientos.buscar(ana, ingreso.id())).contains(ingreso);
    }

    @Test
    void un_ingreso_con_categoria_de_gasto_incumple_la_regla() {
        assertThatThrownBy(() -> registrar.registrarIngreso(ana,
                new NuevoIngreso(BigDecimal.TEN, HOY_EN_BOGOTA, mercado, "Salario", null)))
                .isInstanceOfSatisfying(ReglaDeMovimientoIncumplida.class,
                        error -> assertThat(error.motivo()).isEqualTo(Motivo.CATEGORIA_NO_ES_DE_INGRESO));
        assertThat(movimientos.cantidad(ana)).isZero();
    }

    @Test
    void un_ingreso_con_categoria_ajena_o_inexistente_no_la_encuentra() {
        UUID ajena = categorias.agregar(UUID.randomUUID(), TipoDeCategoria.INGRESO, "Salario");

        assertThatThrownBy(() -> registrar.registrarIngreso(ana,
                new NuevoIngreso(BigDecimal.TEN, HOY_EN_BOGOTA, ajena, "Salario", null)))
                .isInstanceOf(CategoriaNoEncontrada.class);
        assertThatThrownBy(() -> registrar.registrarIngreso(ana,
                new NuevoIngreso(BigDecimal.TEN, HOY_EN_BOGOTA, UUID.randomUUID(), "Salario", null)))
                .isInstanceOf(CategoriaNoEncontrada.class);
    }

    @Test
    void la_fecha_no_puede_ser_futura_en_bogota_ni_de_hace_mas_de_diez_anios() {
        assertThatThrownBy(() -> registrar.registrarIngreso(ana,
                new NuevoIngreso(BigDecimal.TEN, HOY_EN_BOGOTA.plusDays(1), salario, "Salario", null)))
                .isInstanceOfSatisfying(ReglaDeMovimientoIncumplida.class,
                        error -> assertThat(error.motivo()).isEqualTo(Motivo.FECHA_FUTURA));
        assertThatThrownBy(() -> registrar.registrarIngreso(ana,
                new NuevoIngreso(BigDecimal.TEN, HOY_EN_BOGOTA.minusYears(10).minusDays(1), salario, "Salario", null)))
                .isInstanceOfSatisfying(ReglaDeMovimientoIncumplida.class,
                        error -> assertThat(error.motivo()).isEqualTo(Motivo.FECHA_DEMASIADO_ANTIGUA));

        assertThat(registrar.registrarIngreso(ana,
                new NuevoIngreso(BigDecimal.TEN, HOY_EN_BOGOTA.minusYears(10), salario, "Salario", null)))
                .isNotNull();
    }

    // ---------- Gasto con comercio nuevo ----------

    @Test
    void un_comercio_nuevo_se_crea_con_su_categoria_por_defecto_y_la_propone_a_las_lineas() {
        Movimiento gasto = registrar.registrarGasto(ana, new NuevoGasto(HOY_EN_BOGOTA, "Éxito", mercado, null, null,
                List.of(new NuevaLinea("Arroz", new BigDecimal("2"), new BigDecimal("8500"), null),
                        new NuevaLinea("Jabón", null, new BigDecimal("12000"), aseo))));

        Comercio exito = comercios.buscarPorNombre(ana, "éxito").orElseThrow();
        assertThat(exito.categoriaId()).isEqualTo(mercado);
        assertThat(gasto.comercioId()).isEqualTo(exito.id());
        assertThat(gasto.descripcion()).isEqualTo("Éxito");
        assertThat(gasto.importe()).isEqualTo(new BigDecimal("20500.00"));
        assertThat(gasto.lineas()).extracting(LineaDeGasto::numero, LineaDeGasto::categoriaId)
                .containsExactly(org.assertj.core.groups.Tuple.tuple(1, mercado), org.assertj.core.groups.Tuple.tuple(2, aseo));
        assertThat(gasto.lineas().get(1).cantidad()).isEqualTo(new BigDecimal("1.000"));
    }

    @Test
    void un_comercio_nuevo_sin_categoria_incumple_la_regla_y_no_se_crea() {
        assertThatThrownBy(() -> registrar.registrarGasto(ana, gastoEn("Éxito", null, null)))
                .isInstanceOfSatisfying(ReglaDeMovimientoIncumplida.class,
                        error -> assertThat(error.motivo()).isEqualTo(Motivo.CATEGORIA_DEL_COMERCIO_OBLIGATORIA));
        assertThat(comercios.cantidad(ana)).isZero();
    }

    @Test
    void la_categoria_del_comercio_nuevo_debe_ser_de_gasto() {
        assertThatThrownBy(() -> registrar.registrarGasto(ana, gastoEn("Éxito", salario, null)))
                .isInstanceOfSatisfying(ReglaDeMovimientoIncumplida.class,
                        error -> assertThat(error.motivo()).isEqualTo(Motivo.CATEGORIA_NO_ES_DE_GASTO));
        assertThat(comercios.cantidad(ana)).isZero();
    }

    // ---------- Gasto con comercio existente ----------

    @Test
    void un_comercio_existente_se_reconoce_sin_mayusculas_y_conserva_su_categoria() {
        Comercio exito = comercios.agregar(ana, "Éxito", mercado);

        Movimiento gasto = registrar.registrarGasto(ana, gastoEn("  ÉXITO ", aseo, null));

        assertThat(gasto.comercioId()).isEqualTo(exito.id());
        assertThat(gasto.lineas()).extracting(LineaDeGasto::categoriaId).containsExactly(mercado);
        assertThat(comercios.buscar(ana, exito.id()).orElseThrow().categoriaId()).isEqualTo(mercado);
        assertThat(comercios.cantidad(ana)).isEqualTo(1);
    }

    @Test
    void cambiar_la_categoria_de_una_linea_no_cambia_la_del_comercio() {
        Comercio exito = comercios.agregar(ana, "Éxito", mercado);

        Movimiento gasto = registrar.registrarGasto(ana, gastoEn("Éxito", null, aseo));

        assertThat(gasto.lineas()).extracting(LineaDeGasto::categoriaId).containsExactly(aseo);
        assertThat(comercios.buscar(ana, exito.id()).orElseThrow().categoriaId()).isEqualTo(mercado);
    }

    @Test
    void si_otra_peticion_crea_el_comercio_a_la_vez_se_usa_el_suyo() {
        Comercio creadoPorOtra = new Comercio(UUID.randomUUID(), "Éxito", aseo, 0L);
        comercios.adelantarse = creadoPorOtra;

        Movimiento gasto = registrar.registrarGasto(ana, gastoEn("Éxito", mercado, null));

        assertThat(gasto.comercioId()).isEqualTo(creadoPorOtra.id());
        assertThat(gasto.lineas()).extracting(LineaDeGasto::categoriaId).containsExactly(aseo);
    }

    @Test
    void una_linea_con_categoria_de_ingreso_o_ajena_se_rechaza() {
        comercios.agregar(ana, "Éxito", mercado);
        UUID ajena = categorias.agregar(UUID.randomUUID(), TipoDeCategoria.GASTO, "Mercado");

        assertThatThrownBy(() -> registrar.registrarGasto(ana, gastoEn("Éxito", null, salario)))
                .isInstanceOfSatisfying(ReglaDeMovimientoIncumplida.class,
                        error -> assertThat(error.motivo()).isEqualTo(Motivo.CATEGORIA_NO_ES_DE_GASTO));
        assertThatThrownBy(() -> registrar.registrarGasto(ana, gastoEn("Éxito", null, ajena)))
                .isInstanceOf(CategoriaNoEncontrada.class);
        assertThat(movimientos.cantidad(ana)).isZero();
    }

    @Test
    void si_una_linea_no_es_valida_el_comercio_nuevo_no_se_crea() {
        assertThatThrownBy(() -> registrar.registrarGasto(ana, gastoEn("Éxito", mercado, salario)))
                .isInstanceOfSatisfying(ReglaDeMovimientoIncumplida.class,
                        error -> assertThat(error.motivo()).isEqualTo(Motivo.CATEGORIA_NO_ES_DE_GASTO));
        assertThatThrownBy(() -> registrar.registrarGasto(ana, new NuevoGasto(HOY_EN_BOGOTA, "Éxito", mercado,
                null, null, List.of(new NuevaLinea("Arroz", BigDecimal.ONE, BigDecimal.ZERO, null)))))
                .isInstanceOf(IllegalArgumentException.class);

        assertThat(comercios.cantidad(ana)).isZero();
    }

    @Test
    void el_comercio_de_otra_persona_no_se_reutiliza() {
        UUID luis = UUID.randomUUID();
        Comercio deLuis = comercios.agregar(luis, "Éxito", categorias.agregar(luis, TipoDeCategoria.GASTO, "Ropa"));

        Movimiento gasto = registrar.registrarGasto(ana, gastoEn("Éxito", mercado, null));

        assertThat(gasto.comercioId()).isNotEqualTo(deLuis.id());
        assertThat(gasto.lineas()).extracting(LineaDeGasto::categoriaId).containsExactly(mercado);
    }

    private NuevoGasto gastoEn(String comercio, UUID categoriaComercio, UUID categoriaLinea) {
        return new NuevoGasto(HOY_EN_BOGOTA, comercio, categoriaComercio, null, null,
                List.of(new NuevaLinea("Producto", BigDecimal.ONE, new BigDecimal("1000"), categoriaLinea)));
    }
}
