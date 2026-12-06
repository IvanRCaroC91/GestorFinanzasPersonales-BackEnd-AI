package com.smartkash.finanzas.categorias.aplicacion;

import com.smartkash.finanzas.categorias.dominio.Categoria;
import com.smartkash.finanzas.categorias.dominio.CategoriaNoEncontrada;
import com.smartkash.finanzas.categorias.dominio.ConflictoDeCategoria;
import com.smartkash.finanzas.categorias.puertos.RepositorioCategorias;

import java.util.Objects;
import java.util.UUID;

/**
 * Caso de uso: cambiar el nombre, el color o el ícono de una categoría propia. El tipo no cambia.
 */
public class ActualizarCategoria {

    private final RepositorioCategorias categorias;

    public ActualizarCategoria(RepositorioCategorias categorias) {
        this.categorias = Objects.requireNonNull(categorias, "El repositorio es obligatorio");
    }

    /**
     * Aplica los cambios pedidos. Si nada cambia de verdad, devuelve la categoría sin guardar.
     *
     * @return la categoría como quedó
     * @throws CategoriaNoEncontrada    si no existe o es ajena
     * @throws ConflictoDeCategoria     si la versión es vieja o el nombre nuevo ya se usa en ese tipo
     * @throws IllegalArgumentException si el nombre, el color o el ícono son inválidos
     */
    public Categoria actualizar(UUID usuarioId, UUID categoriaId, CambiosDeCategoria cambios) {
        Objects.requireNonNull(usuarioId, "El usuario es obligatorio");
        Objects.requireNonNull(categoriaId, "La categoría es obligatoria");
        Objects.requireNonNull(cambios, "Los cambios son obligatorios");

        Categoria actual = categorias.buscar(usuarioId, categoriaId)
                .orElseThrow(CategoriaNoEncontrada::new);
        if (actual.version() != cambios.version()) {
            throw ConflictoDeCategoria.versionDesactualizada();
        }

        Categoria cambiada = aplicar(actual, cambios);
        if (cambiada.equals(actual)) {
            return actual;
        }
        boolean nombreCambiado = !cambiada.nombre().equals(actual.nombre());
        if (nombreCambiado && categorias.existeNombre(usuarioId, actual.tipo(), cambiada.nombre(), actual.id())) {
            throw ConflictoDeCategoria.nombreRepetido();
        }
        return categorias.actualizar(usuarioId, cambiada);
    }

    private static Categoria aplicar(Categoria categoria, CambiosDeCategoria cambios) {
        Categoria resultado = categoria;
        if (cambios.nombre() != null) {
            resultado = resultado.renombrar(cambios.nombre());
        }
        if (cambios.color() != null) {
            resultado = resultado.conColor(cambios.color());
        }
        if (cambios.icono() != null) {
            resultado = resultado.conIcono(cambios.icono());
        }
        return resultado;
    }
}
