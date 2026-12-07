package com.smartkash.finanzas.presupuestos.adaptadores.persistencia;

import com.smartkash.finanzas.EnParalelo;
import com.smartkash.finanzas.PruebaConContenedores;
import com.smartkash.finanzas.presupuestos.aplicacion.CambiarLimite;
import com.smartkash.finanzas.presupuestos.aplicacion.CrearPresupuesto;
import com.smartkash.finanzas.presupuestos.aplicacion.CopiarPresupuestos;
import com.smartkash.finanzas.presupuestos.dominio.ConflictoDePresupuesto;
import com.smartkash.finanzas.presupuestos.dominio.CopiaDePresupuestos;
import com.smartkash.finanzas.presupuestos.dominio.Presupuesto;
import com.smartkash.finanzas.presupuestos.dominio.PresupuestoNoEncontrado;
import com.smartkash.finanzas.presupuestos.dominio.ResultadoCopia;
import com.smartkash.finanzas.presupuestos.puertos.RepositorioPresupuestos;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Pruebas del adaptador JPA de presupuestos contra PostgreSQL real: conversión del mes,
 * aislamiento por propietario y traducción de las carreras de unicidad y de versión.
 */
@SpringBootTest
class RepositorioPresupuestosJpaTest extends PruebaConContenedores {

    private static final YearMonth DICIEMBRE = YearMonth.of(2026, 12);
    private static final int HILOS = 8;

    @Autowired
    private RepositorioPresupuestos repositorio;

    @Autowired
    private CrearPresupuesto crearPresupuesto;

    @Autowired
    private CambiarLimite cambiarLimite;

    @Autowired
    private CopiarPresupuestos copiarPresupuestos;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void guardar_y_releer_devuelve_el_mismo_presupuesto_con_el_mes_en_su_primer_dia() {
        UUID usuario = UUID.randomUUID();
        Presupuesto nuevo = presupuesto(categoriaDeGasto(usuario), DICIEMBRE, "1000");

        Presupuesto guardado = repositorio.guardar(usuario, nuevo);

        assertThat(guardado).isEqualTo(nuevo);
        assertThat(repositorio.buscar(usuario, nuevo.id())).contains(nuevo);
        assertThat(jdbc.queryForObject("SELECT mes FROM presupuestos WHERE id = ?", LocalDate.class, nuevo.id()))
                .isEqualTo(LocalDate.of(2026, 12, 1));
    }

    @Test
    void listar_devuelve_solo_los_del_usuario_en_el_mes() {
        UUID usuario = UUID.randomUUID();
        UUID otro = UUID.randomUUID();
        UUID categoria = categoriaDeGasto(usuario);
        Presupuesto diciembre = repositorio.guardar(usuario, presupuesto(categoria, DICIEMBRE, "10"));
        repositorio.guardar(usuario, presupuesto(categoria, DICIEMBRE.plusMonths(1), "10"));
        repositorio.guardar(otro, presupuesto(categoriaDeGasto(otro), DICIEMBRE, "10"));

        assertThat(repositorio.listar(usuario, DICIEMBRE)).containsExactly(diciembre);
    }

    @Test
    void existe_es_por_usuario_categoria_y_mes() {
        UUID usuario = UUID.randomUUID();
        UUID categoria = categoriaDeGasto(usuario);
        repositorio.guardar(usuario, presupuesto(categoria, DICIEMBRE, "10"));

        assertThat(repositorio.existe(usuario, categoria, DICIEMBRE)).isTrue();
        assertThat(repositorio.existe(usuario, categoria, DICIEMBRE.plusMonths(1))).isFalse();
        assertThat(repositorio.existe(UUID.randomUUID(), categoria, DICIEMBRE)).isFalse();
    }

    // ---------- Carrera de unicidad ----------

    @Test
    void un_duplicado_que_llega_a_la_base_se_traduce_a_conflicto() {
        UUID usuario = UUID.randomUUID();
        UUID categoria = categoriaDeGasto(usuario);
        repositorio.guardar(usuario, presupuesto(categoria, DICIEMBRE, "10"));

        assertThatThrownBy(() -> repositorio.guardar(usuario, presupuesto(categoria, DICIEMBRE, "20")))
                .isInstanceOfSatisfying(ConflictoDePresupuesto.class, conflicto -> {
                    assertThat(conflicto.motivo()).isEqualTo(ConflictoDePresupuesto.Motivo.PRESUPUESTO_DUPLICADO);
                    assertThat(conflicto.getCause()).isInstanceOf(DataIntegrityViolationException.class);
                    assertThat(conflicto.getCause().getMessage()).contains("uq_presupuestos_categoria_mes");
                });
        assertThat(repositorio.listar(usuario, DICIEMBRE)).hasSize(1);
    }

    @Test
    void creaciones_simultaneas_del_mismo_presupuesto_dejan_una_sola_fila() {
        UUID usuario = UUID.randomUUID();
        UUID categoria = categoriaDeGasto(usuario);

        EnParalelo.Resultado resultado = EnParalelo.ejecutar(HILOS,
                () -> crearPresupuesto.crear(usuario, categoria, DICIEMBRE, new BigDecimal("100")));

        assertThat(resultado.exitos()).isEqualTo(1);
        assertThat(resultado.errores()).hasSize(HILOS - 1)
                .allSatisfy(error -> assertThat(error).isInstanceOfSatisfying(ConflictoDePresupuesto.class,
                        conflicto -> assertThat(conflicto.motivo())
                                .isEqualTo(ConflictoDePresupuesto.Motivo.PRESUPUESTO_DUPLICADO)));
        assertThat(repositorio.listar(usuario, DICIEMBRE)).hasSize(1);
    }

    @Test
    void otra_violacion_de_la_base_no_se_disfraza_de_conflicto() {
        UUID usuario = UUID.randomUUID();
        Presupuesto sinCategoria = presupuesto(UUID.randomUUID(), DICIEMBRE, "10");

        assertThatThrownBy(() -> repositorio.guardar(usuario, sinCategoria))
                .isInstanceOf(DataIntegrityViolationException.class)
                .isNotInstanceOf(ConflictoDePresupuesto.class)
                .hasMessageContaining("fk_presupuestos_categoria");
    }

    // ---------- Carrera de versión ----------

    @Test
    void actualizar_guarda_el_limite_y_sube_la_version() {
        UUID usuario = UUID.randomUUID();
        Presupuesto original = repositorio.guardar(usuario, presupuesto(categoriaDeGasto(usuario), DICIEMBRE, "10"));

        Presupuesto cambiado = repositorio.actualizar(usuario, original.conLimite(new BigDecimal("25")));

        assertThat(cambiado.limite()).isEqualTo(new BigDecimal("25.00"));
        assertThat(cambiado.version()).isEqualTo(1);
        assertThat(repositorio.buscar(usuario, original.id())).contains(cambiado);
    }

    @Test
    void dos_actualizaciones_con_la_misma_version_solo_dejan_ganar_a_una() {
        UUID usuario = UUID.randomUUID();
        Presupuesto leidoPorLasDos = repositorio.guardar(usuario, presupuesto(categoriaDeGasto(usuario), DICIEMBRE, "10"));

        repositorio.actualizar(usuario, leidoPorLasDos.conLimite(new BigDecimal("20")));

        assertThatThrownBy(() -> repositorio.actualizar(usuario, leidoPorLasDos.conLimite(new BigDecimal("30"))))
                .isInstanceOfSatisfying(ConflictoDePresupuesto.class, conflicto -> {
                    assertThat(conflicto.motivo()).isEqualTo(ConflictoDePresupuesto.Motivo.VERSION_DESACTUALIZADA);
                    assertThat(conflicto.getCause()).isInstanceOf(OptimisticLockingFailureException.class);
                });
        assertThat(repositorio.buscar(usuario, leidoPorLasDos.id()))
                .hasValueSatisfying(guardado -> {
                    assertThat(guardado.limite()).isEqualTo(new BigDecimal("20.00"));
                    assertThat(guardado.version()).isEqualTo(1);
                });
    }

    @Test
    void cambios_simultaneos_con_la_misma_version_dejan_ganar_a_uno_solo() {
        UUID usuario = UUID.randomUUID();
        Presupuesto original = repositorio.guardar(usuario, presupuesto(categoriaDeGasto(usuario), DICIEMBRE, "10"));
        AtomicInteger limite = new AtomicInteger(100);

        EnParalelo.Resultado resultado = EnParalelo.ejecutar(HILOS, () -> cambiarLimite.cambiar(
                usuario, original.id(), BigDecimal.valueOf(limite.incrementAndGet()), 0L));

        assertThat(resultado.exitos()).isEqualTo(1);
        assertThat(resultado.errores()).hasSize(HILOS - 1)
                .allSatisfy(error -> assertThat(error).isInstanceOfSatisfying(ConflictoDePresupuesto.class,
                        conflicto -> assertThat(conflicto.motivo())
                                .isEqualTo(ConflictoDePresupuesto.Motivo.VERSION_DESACTUALIZADA)));
        assertThat(jdbc.queryForObject("SELECT version FROM presupuestos WHERE id = ?", Long.class, original.id()))
                .isEqualTo(1L);
    }

    // ---------- Aislamiento entre usuarios ----------

    @Test
    void un_presupuesto_ajeno_no_se_encuentra_ni_se_cambia_ni_se_elimina() {
        UUID dueno = UUID.randomUUID();
        UUID intruso = UUID.randomUUID();
        Presupuesto ajeno = repositorio.guardar(dueno, presupuesto(categoriaDeGasto(dueno), DICIEMBRE, "10"));

        assertThat(repositorio.buscar(intruso, ajeno.id())).isEmpty();
        assertThatThrownBy(() -> repositorio.actualizar(intruso, ajeno.conLimite(BigDecimal.ONE)))
                .isInstanceOf(PresupuestoNoEncontrado.class);
        assertThat(repositorio.eliminar(intruso, ajeno.id())).isFalse();
        assertThat(repositorio.buscar(dueno, ajeno.id())).contains(ajeno);
    }

    @Test
    void eliminar_borra_el_propio_y_devuelve_si_existia() {
        UUID usuario = UUID.randomUUID();
        Presupuesto propio = repositorio.guardar(usuario, presupuesto(categoriaDeGasto(usuario), DICIEMBRE, "10"));

        assertThat(repositorio.eliminar(usuario, propio.id())).isTrue();
        assertThat(repositorio.eliminar(usuario, propio.id())).isFalse();
        assertThat(repositorio.buscar(usuario, propio.id())).isEmpty();
    }

    // ---------- Copia entre meses ----------

    @Test
    void copias_simultaneas_crean_cada_presupuesto_una_sola_vez_y_cuadran_creados_y_omitidos() {
        UUID usuario = UUID.randomUUID();
        for (int i = 0; i < 5; i++) {
            repositorio.guardar(usuario, presupuesto(categoriaDeGasto(usuario), DICIEMBRE, "100"));
        }
        YearMonth enero = DICIEMBRE.plusMonths(1);
        List<ResultadoCopia> resultados = new CopyOnWriteArrayList<>();

        EnParalelo.Resultado resultado = EnParalelo.ejecutar(HILOS, () -> resultados.add(
                copiarPresupuestos.copiar(usuario, new CopiaDePresupuestos(DICIEMBRE, enero))));

        assertThat(resultado.exitos()).isEqualTo(HILOS);
        assertThat(resultados).allSatisfy(r -> assertThat(r.creados() + r.omitidos()).isEqualTo(5));
        assertThat(resultados.stream().mapToInt(ResultadoCopia::creados).sum()).isEqualTo(5);
        assertThat(repositorio.listar(usuario, enero)).hasSize(5);
    }

    private static Presupuesto presupuesto(UUID categoria, YearMonth mes, String limite) {
        return new Presupuesto(UUID.randomUUID(), categoria, mes, new BigDecimal(limite), 0L);
    }

    private UUID categoriaDeGasto(UUID usuario) {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO categorias (id, usuario_ref, tipo, nombre) VALUES (?, ?, 'GASTO', ?)",
                id, usuario, "Gasto " + id);
        return id;
    }
}
