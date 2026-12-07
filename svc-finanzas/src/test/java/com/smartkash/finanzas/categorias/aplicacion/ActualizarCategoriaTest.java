package com.smartkash.finanzas.categorias.aplicacion;

import com.smartkash.finanzas.categorias.dominio.Categoria;
import com.smartkash.finanzas.categorias.dominio.CategoriaNoEncontrada;
import com.smartkash.finanzas.categorias.dominio.ConflictoDeCategoria;
import com.smartkash.finanzas.categorias.dominio.TipoDeCategoria;
import com.smartkash.finanzas.categorias.puertos.RepositorioCategorias;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Reglas del caso de uso que cambia nombre, color o ícono, con un repositorio en memoria.
 */
class ActualizarCategoriaTest {

    private static final UUID ANA = UUID.randomUUID();

    private final RepositorioEnMemoria repositorio = new RepositorioEnMemoria();
    private final ActualizarCategoria actualizar = new ActualizarCategoria(repositorio);

    @Test
    void cambia_solo_el_color_sin_comprobar_el_nombre() {
        Categoria viajes = repositorio.agregar(new Categoria(UUID.randomUUID(), TipoDeCategoria.GASTO, "Viajes", 0L));

        Categoria resultado = actualizar.actualizar(ANA, viajes.id(), new CambiosDeCategoria(null, "#123ABC", null, 0L));

        assertThat(resultado.color()).isEqualTo("#123ABC");
        assertThat(resultado.nombre()).isEqualTo("Viajes");
        assertThat(resultado.icono()).isNull();
        assertThat(repositorio.consultasDeNombre).isZero();
        assertThat(repositorio.actualizaciones).isEqualTo(1);
    }

    @Test
    void cambia_nombre_color_e_icono_a_la_vez() {
        Categoria viajes = repositorio.agregar(new Categoria(UUID.randomUUID(), TipoDeCategoria.GASTO, "Viajes", 0L));

        Categoria resultado = actualizar.actualizar(ANA, viajes.id(),
                new CambiosDeCategoria("Vacaciones", "#000000", "plane", 0L));

        assertThat(resultado).isEqualTo(new Categoria(viajes.id(), TipoDeCategoria.GASTO, "Vacaciones", "#000000", "plane", 0L));
    }

    @Test
    void sin_cambios_reales_no_guarda() {
        Categoria viajes = repositorio.agregar(
                new Categoria(UUID.randomUUID(), TipoDeCategoria.GASTO, "Viajes", "#000000", "plane", 2L));

        Categoria resultado = actualizar.actualizar(ANA, viajes.id(), new CambiosDeCategoria("Viajes", "#000000", "plane", 2L));

        assertThat(resultado).isEqualTo(viajes);
        assertThat(repositorio.actualizaciones).isZero();
    }

    @Test
    void una_version_desactualizada_es_un_conflicto() {
        Categoria viajes = repositorio.agregar(new Categoria(UUID.randomUUID(), TipoDeCategoria.GASTO, "Viajes", 1L));

        assertThatThrownBy(() -> actualizar.actualizar(ANA, viajes.id(), new CambiosDeCategoria(null, "#000000", null, 0L)))
                .isInstanceOfSatisfying(ConflictoDeCategoria.class, conflicto ->
                        assertThat(conflicto.motivo()).isEqualTo(ConflictoDeCategoria.Motivo.VERSION_DESACTUALIZADA));
        assertThat(repositorio.actualizaciones).isZero();
    }

    @Test
    void un_nombre_usado_por_otra_categoria_es_un_conflicto() {
        repositorio.agregar(new Categoria(UUID.randomUUID(), TipoDeCategoria.GASTO, "Ocio", 0L));
        Categoria viajes = repositorio.agregar(new Categoria(UUID.randomUUID(), TipoDeCategoria.GASTO, "Viajes", 0L));

        assertThatThrownBy(() -> actualizar.actualizar(ANA, viajes.id(), new CambiosDeCategoria("OCIO", null, null, 0L)))
                .isInstanceOfSatisfying(ConflictoDeCategoria.class, conflicto ->
                        assertThat(conflicto.motivo()).isEqualTo(ConflictoDeCategoria.Motivo.NOMBRE_REPETIDO));
    }

    @Test
    void una_categoria_inexistente_o_ajena_no_se_encuentra() {
        assertThatThrownBy(() -> actualizar.actualizar(ANA, UUID.randomUUID(), new CambiosDeCategoria("X", null, null, 0L)))
                .isInstanceOf(CategoriaNoEncontrada.class);
    }

    @Test
    void un_color_invalido_se_rechaza_sin_guardar() {
        Categoria viajes = repositorio.agregar(new Categoria(UUID.randomUUID(), TipoDeCategoria.GASTO, "Viajes", 0L));

        assertThatThrownBy(() -> actualizar.actualizar(ANA, viajes.id(), new CambiosDeCategoria(null, "rojo", null, 0L)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(repositorio.actualizaciones).isZero();
    }

    /** Repositorio falso de una sola persona ({@link #ANA}). */
    private static final class RepositorioEnMemoria implements RepositorioCategorias {

        private final List<Categoria> categorias = new ArrayList<>();
        private int consultasDeNombre;
        private int actualizaciones;

        Categoria agregar(Categoria categoria) {
            categorias.add(categoria);
            return categoria;
        }

        @Override
        public void sembrarSiFalta(UUID usuarioId, List<Categoria> iniciales) {
            throw new UnsupportedOperationException();
        }

        @Override
        public List<Categoria> listar(UUID usuarioId) {
            return ANA.equals(usuarioId) ? List.copyOf(categorias) : List.of();
        }

        @Override
        public Optional<Categoria> buscar(UUID usuarioId, UUID categoriaId) {
            return listar(usuarioId).stream().filter(c -> c.id().equals(categoriaId)).findFirst();
        }

        @Override
        public boolean existeNombre(UUID usuarioId, TipoDeCategoria tipo, String nombre, UUID excepto) {
            consultasDeNombre++;
            return listar(usuarioId).stream().anyMatch(c -> c.tipo() == tipo
                    && c.nombre().equalsIgnoreCase(nombre) && !c.id().equals(excepto));
        }

        @Override
        public Categoria guardar(UUID usuarioId, Categoria categoria) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Categoria actualizar(UUID usuarioId, Categoria categoria) {
            actualizaciones++;
            return categoria;
        }

        @Override
        public boolean enUso(UUID usuarioId, UUID categoriaId) {
            throw new UnsupportedOperationException();
        }

        @Override
        public boolean eliminar(UUID usuarioId, UUID categoriaId) {
            throw new UnsupportedOperationException();
        }
    }
}
