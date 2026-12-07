package com.smartkash.finanzas.categorias.aplicacion;

import com.smartkash.finanzas.categorias.dominio.CategoriaNoEncontrada;
import com.smartkash.finanzas.categorias.dominio.ConflictoDeCategoria;
import com.smartkash.finanzas.categorias.puertos.RepositorioCategorias;

import java.util.Objects;
import java.util.UUID;

/**
 * Caso de uso: eliminar una categoría que no se usa.
 *
 * <p>Una categoría con movimientos (también anulados), líneas de gasto, comercios o
 * presupuestos no se elimina, para no romper el historial ni los informes. Las categorías que
 * se sembraron por defecto se tratan como propias: una vez copiadas son de la persona.</p>
 */
public class EliminarCategoria {

    private final RepositorioCategorias categorias;

    public EliminarCategoria(RepositorioCategorias categorias) {
        this.categorias = Objects.requireNonNull(categorias, "El repositorio de categorías es obligatorio");
    }

    /**
     * @throws CategoriaNoEncontrada si la categoría no existe o es de otro usuario
     * @throws ConflictoDeCategoria  si la categoría está en uso
     */
    public void eliminar(UUID usuarioId, UUID categoriaId) {
        Objects.requireNonNull(usuarioId, "El usuario es obligatorio");
        Objects.requireNonNull(categoriaId, "La categoría es obligatoria");
        if (categorias.buscar(usuarioId, categoriaId).isEmpty()) {
            throw new CategoriaNoEncontrada();
        }
        if (categorias.enUso(usuarioId, categoriaId)) {
            throw ConflictoDeCategoria.enUso();
        }
        if (!categorias.eliminar(usuarioId, categoriaId)) {
            // Otra petición la eliminó entre la búsqueda y el borrado.
            throw new CategoriaNoEncontrada();
        }
    }
}
