package com.smartkash.finanzas.categorias.aplicacion;

import com.smartkash.finanzas.categorias.dominio.Categoria;
import com.smartkash.finanzas.categorias.dominio.CategoriaNoEncontrada;
import com.smartkash.finanzas.categorias.dominio.ConflictoDeCategoria;
import com.smartkash.finanzas.categorias.puertos.RepositorioCategorias;

import java.util.Objects;
import java.util.UUID;

/** Caso de uso: cambiar el nombre de una categoría propia. */
public class RenombrarCategoria {

    private final RepositorioCategorias categorias;

    public RenombrarCategoria(RepositorioCategorias categorias) {
        this.categorias = Objects.requireNonNull(categorias, "El repositorio es obligatorio");
    }

    /**
     * @param version la que la persona leyó
     * @return la categoría como quedó
     * @throws CategoriaNoEncontrada si no existe o es ajena
     * @throws ConflictoDeCategoria  si la versión es vieja o el nombre está repetido
     */
    public Categoria renombrar(UUID usuarioId, UUID categoriaId, String nombre, long version) {
        Objects.requireNonNull(usuarioId, "El usuario es obligatorio");
        Objects.requireNonNull(categoriaId, "La categoría es obligatoria");

        Categoria actual = categorias.buscar(usuarioId, categoriaId)
                .orElseThrow(CategoriaNoEncontrada::new);
        if (actual.version() != version) {
            throw ConflictoDeCategoria.versionDesactualizada();
        }
        Categoria cambiada = actual.renombrar(nombre);
        if (cambiada.equals(actual)) {
            return actual;
        }
        if (categorias.existeNombre(usuarioId, actual.tipo(), cambiada.nombre(), actual.id())) {
            throw ConflictoDeCategoria.nombreRepetido();
        }
        return categorias.actualizar(usuarioId, cambiada);
    }
}