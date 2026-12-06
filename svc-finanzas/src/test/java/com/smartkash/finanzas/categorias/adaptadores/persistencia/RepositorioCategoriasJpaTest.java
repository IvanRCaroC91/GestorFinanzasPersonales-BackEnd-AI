package com.smartkash.finanzas.categorias.adaptadores.persistencia;

import com.smartkash.finanzas.EnParalelo;
import com.smartkash.finanzas.PruebaConContenedores;
import com.smartkash.finanzas.categorias.aplicacion.ConsultarCategorias;
import com.smartkash.finanzas.categorias.dominio.Categoria;
import com.smartkash.finanzas.categorias.dominio.CategoriaNoEncontrada;
import com.smartkash.finanzas.categorias.dominio.CategoriasPorDefecto;
import com.smartkash.finanzas.categorias.dominio.ConflictoDeCategoria;
import com.smartkash.finanzas.categorias.dominio.TipoDeCategoria;
import com.smartkash.finanzas.categorias.puertos.RepositorioCategorias;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Pruebas del adaptador JPA de categorías contra PostgreSQL real: siembra concurrente,
 * carreras de unicidad y de versión, y aislamiento por propietario.
 */
@SpringBootTest
class RepositorioCategoriasJpaTest extends PruebaConContenedores {

    private static final int HILOS = 8;
    private static final int CATEGORIAS_POR_DEFECTO = CategoriasPorDefecto.nuevas().size();

    @Autowired
    private RepositorioCategorias repositorio;

    @Autowired
    private ConsultarCategorias consultarCategorias;

    @Autowired
    private JdbcTemplate jdbc;

    // ---------- Siembra ----------

    @Test
    void sembrar_dos_veces_no_duplica() {
        UUID usuario = UUID.randomUUID();

        repositorio.sembrarSiFalta(usuario, CategoriasPorDefecto.nuevas());
        repositorio.sembrarSiFalta(usuario, CategoriasPorDefecto.nuevas());

        assertThat(repositorio.listar(usuario)).hasSize(CATEGORIAS_POR_DEFECTO);
    }

    @Test
    void consultas_simultaneas_siembran_una_sola_vez() {
        UUID usuario = UUID.randomUUID();

        EnParalelo.Resultado resultado = EnParalelo.ejecutar(HILOS, () -> consultarCategorias.consultar(usuario, null));

        assertThat(resultado.errores()).isEmpty();
        assertThat(resultado.exitos()).isEqualTo(HILOS);
        assertThat(repositorio.listar(usuario)).hasSize(CATEGORIAS_POR_DEFECTO);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM usuarios_sembrados WHERE usuario_ref = ?",
                Integer.class, usuario)).isEqualTo(1);
    }

    // ---------- Carrera de unicidad ----------

    @Test
    void un_nombre_repetido_que_llega_a_la_base_se_traduce_a_conflicto() {
        UUID usuario = UUID.randomUUID();
        repositorio.guardar(usuario, categoria(TipoDeCategoria.GASTO, "Viajes"));

        assertThatThrownBy(() -> repositorio.guardar(usuario, categoria(TipoDeCategoria.GASTO, "VIAJES")))
                .isInstanceOfSatisfying(ConflictoDeCategoria.class, conflicto -> {
                    assertThat(conflicto.motivo()).isEqualTo(ConflictoDeCategoria.Motivo.NOMBRE_REPETIDO);
                    assertThat(conflicto.getCause()).isInstanceOf(DataIntegrityViolationException.class);
                    assertThat(conflicto.getCause().getMessage()).contains("idx_categorias_nombre");
                });
        assertThat(repositorio.listar(usuario)).hasSize(1);
    }

    @Test
    void altas_simultaneas_con_el_mismo_nombre_dejan_una_sola_fila() {
        UUID usuario = UUID.randomUUID();

        EnParalelo.Resultado resultado = EnParalelo.ejecutar(HILOS,
                () -> repositorio.guardar(usuario, categoria(TipoDeCategoria.GASTO, "Viajes")));

        assertThat(resultado.exitos()).isEqualTo(1);
        assertThat(resultado.errores()).hasSize(HILOS - 1)
                .allSatisfy(error -> assertThat(error).isInstanceOf(ConflictoDeCategoria.class));
        assertThat(repositorio.listar(usuario)).hasSize(1);
    }

    // ---------- Carrera de versión ----------

    @Test
    void dos_renombrados_con_la_misma_version_solo_dejan_ganar_a_uno() {
        UUID usuario = UUID.randomUUID();
        Categoria leidaPorLasDos = repositorio.guardar(usuario, categoria(TipoDeCategoria.GASTO, "Viajes"));

        repositorio.actualizar(usuario, leidaPorLasDos.renombrar("Primera"));

        assertThatThrownBy(() -> repositorio.actualizar(usuario, leidaPorLasDos.renombrar("Segunda")))
                .isInstanceOfSatisfying(ConflictoDeCategoria.class, conflicto -> {
                    assertThat(conflicto.motivo()).isEqualTo(ConflictoDeCategoria.Motivo.VERSION_DESACTUALIZADA);
                    assertThat(conflicto.getCause()).isInstanceOf(OptimisticLockingFailureException.class);
                });
        assertThat(repositorio.buscar(usuario, leidaPorLasDos.id()))
                .hasValueSatisfying(guardada -> {
                    assertThat(guardada.nombre()).isEqualTo("Primera");
                    assertThat(guardada.version()).isEqualTo(1);
                });
    }

    // ---------- Aislamiento entre usuarios ----------

    @Test
    void una_categoria_ajena_no_se_encuentra_ni_se_cambia() {
        UUID dueno = UUID.randomUUID();
        UUID intruso = UUID.randomUUID();
        Categoria ajena = repositorio.guardar(dueno, categoria(TipoDeCategoria.GASTO, "Viajes"));

        assertThat(repositorio.buscar(intruso, ajena.id())).isEmpty();
        assertThat(repositorio.listar(intruso)).isEmpty();
        assertThat(repositorio.existeNombre(intruso, TipoDeCategoria.GASTO, "Viajes", null)).isFalse();
        assertThatThrownBy(() -> repositorio.actualizar(intruso, ajena.renombrar("Robada")))
                .isInstanceOf(CategoriaNoEncontrada.class);
        assertThat(repositorio.buscar(dueno, ajena.id())).contains(ajena);
    }

    private static Categoria categoria(TipoDeCategoria tipo, String nombre) {
        return new Categoria(UUID.randomUUID(), tipo, nombre, 0L);
    }
}
