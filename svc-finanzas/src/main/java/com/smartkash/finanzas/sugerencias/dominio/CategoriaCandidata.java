package com.smartkash.finanzas.sugerencias.dominio;

import java.util.Objects;
import java.util.UUID;

/**
 * Categoría del usuario entre las que se puede elegir la sugerencia. Solo lleva lo que necesita
 * el proveedor para decidir: el identificador y el nombre.
 *
 * @param id     identificador de la categoría
 * @param nombre nombre visible, sin espacios sobrantes
 */
public record CategoriaCandidata(UUID id, String nombre) {

    public CategoriaCandidata {
        Objects.requireNonNull(id, "El identificador es obligatorio");
        Objects.requireNonNull(nombre, "El nombre es obligatorio");
        nombre = nombre.strip();
        if (nombre.isEmpty()) {
            throw new IllegalArgumentException("El nombre no puede estar vacío");
        }
    }
}
