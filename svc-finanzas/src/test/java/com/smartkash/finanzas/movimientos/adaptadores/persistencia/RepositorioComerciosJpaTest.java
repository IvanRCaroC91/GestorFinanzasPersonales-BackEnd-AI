package com.smartkash.finanzas.movimientos.adaptadores.persistencia;

import com.smartkash.finanzas.PruebaConContenedores;
import com.smartkash.finanzas.movimientos.dominio.Comercio;
import com.smartkash.finanzas.movimientos.dominio.ComercioNoEncontrado;
import com.smartkash.finanzas.movimientos.dominio.ConflictoDeComercio;
import com.smartkash.finanzas.movimientos.puertos.RepositorioComercios;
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
 * Pruebas del adaptador JPA de comercios contra PostgreSQL real: búsqueda por nombre sin
 * distinguir mayúsculas, aislamiento por propietario y traducción de conflictos.
 */
@SpringBootTest
class RepositorioComerciosJpaTest extends PruebaConContenedores {

    @Autowired
    private RepositorioComercios repositorio;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void guardar_y_releer_devuelve_el_mismo_comercio() {
        UUID usuario = UUID.randomUUID();
        Comercio exito = comercio("Éxito", categoriaDeGasto(usuario));

        assertThat(repositorio.guardar(usuario, exito)).isEqualTo(exito);
        assertThat(repositorio.buscar(usuario, exito.id())).contains(exito);
    }

    @Test
    void busca_por_nombre_sin_distinguir_mayusculas_ni_espacios() {
        UUID usuario = UUID.randomUUID();
        Comercio exito = repositorio.guardar(usuario, comercio("Éxito", categoriaDeGasto(usuario)));

        assertThat(repositorio.buscarPorNombre(usuario, "  éXITO ")).contains(exito);
        assertThat(repositorio.buscarPorNombre(usuario, "Éxito Calle 80")).isEmpty();
        assertThat(repositorio.buscarPorNombre(UUID.randomUUID(), "Éxito")).isEmpty();
    }

    @Test
    void listar_filtra_por_dueno_y_por_texto_sin_tratar_los_comodines_como_tales() {
        UUID usuario = UUID.randomUUID();
        UUID mercado = categoriaDeGasto(usuario);
        Comercio exito = repositorio.guardar(usuario, comercio("Éxito", mercado));
        Comercio d1 = repositorio.guardar(usuario, comercio("D1", mercado));
        Comercio porcentaje = repositorio.guardar(usuario, comercio("Tienda 100%", mercado));
        UUID otro = UUID.randomUUID();
        repositorio.guardar(otro, comercio("Éxito", categoriaDeGasto(otro)));

        assertThat(repositorio.listar(usuario, null)).containsExactlyInAnyOrder(exito, d1, porcentaje);
        assertThat(repositorio.listar(usuario, "éxi")).containsExactly(exito);
        assertThat(repositorio.listar(usuario, "%")).containsExactly(porcentaje);
    }

    @Test
    void un_nombre_repetido_se_traduce_a_conflicto() {
        UUID usuario = UUID.randomUUID();
        UUID mercado = categoriaDeGasto(usuario);
        repositorio.guardar(usuario, comercio("Éxito", mercado));

        assertThatThrownBy(() -> repositorio.guardar(usuario, comercio("ÉXITO", mercado)))
                .isInstanceOfSatisfying(ConflictoDeComercio.class, conflicto -> {
                    assertThat(conflicto.motivo()).isEqualTo(ConflictoDeComercio.Motivo.NOMBRE_REPETIDO);
                    assertThat(conflicto.getCause()).isInstanceOf(DataIntegrityViolationException.class);
                });
    }

    @Test
    void otra_violacion_de_la_base_no_se_disfraza_de_conflicto() {
        assertThatThrownBy(() -> repositorio.guardar(UUID.randomUUID(), comercio("Éxito", UUID.randomUUID())))
                .isInstanceOf(DataIntegrityViolationException.class)
                .isNotInstanceOf(ConflictoDeComercio.class)
                .hasMessageContaining("fk_comercios_categoria");
    }

    @Test
    void actualizar_cambia_la_categoria_y_sube_la_version() {
        UUID usuario = UUID.randomUUID();
        Comercio exito = repositorio.guardar(usuario, comercio("Éxito", categoriaDeGasto(usuario)));
        UUID aseo = categoriaDeGasto(usuario);

        Comercio cambiado = repositorio.actualizar(usuario, exito.conCategoria(aseo));

        assertThat(cambiado.categoriaId()).isEqualTo(aseo);
        assertThat(cambiado.version()).isEqualTo(1L);
        assertThat(repositorio.buscar(usuario, exito.id())).contains(cambiado);
    }

    @Test
    void una_version_desactualizada_se_traduce_a_conflicto() {
        UUID usuario = UUID.randomUUID();
        Comercio leido = repositorio.guardar(usuario, comercio("Éxito", categoriaDeGasto(usuario)));
        repositorio.actualizar(usuario, leido.conCategoria(categoriaDeGasto(usuario)));

        assertThatThrownBy(() -> repositorio.actualizar(usuario, leido.conCategoria(categoriaDeGasto(usuario))))
                .isInstanceOfSatisfying(ConflictoDeComercio.class, conflicto -> {
                    assertThat(conflicto.motivo()).isEqualTo(ConflictoDeComercio.Motivo.VERSION_DESACTUALIZADA);
                    assertThat(conflicto.getCause()).isInstanceOf(OptimisticLockingFailureException.class);
                });
    }

    @Test
    void un_comercio_ajeno_no_se_encuentra_ni_se_cambia() {
        UUID dueno = UUID.randomUUID();
        Comercio ajeno = repositorio.guardar(dueno, comercio("Éxito", categoriaDeGasto(dueno)));
        UUID intruso = UUID.randomUUID();

        assertThat(repositorio.buscar(intruso, ajeno.id())).isEmpty();
        assertThatThrownBy(() -> repositorio.actualizar(intruso, ajeno.conCategoria(categoriaDeGasto(intruso))))
                .isInstanceOf(ComercioNoEncontrado.class);
        assertThat(repositorio.buscar(dueno, ajeno.id())).contains(ajeno);
    }

    private static Comercio comercio(String nombre, UUID categoria) {
        return new Comercio(UUID.randomUUID(), nombre, categoria, 0L);
    }

    private UUID categoriaDeGasto(UUID usuario) {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO categorias (id, usuario_ref, tipo, nombre) VALUES (?, ?, 'GASTO', ?)",
                id, usuario, "Gasto " + id);
        return id;
    }
}
