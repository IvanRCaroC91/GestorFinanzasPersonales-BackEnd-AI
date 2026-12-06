package com.smartkash.finanzas.movimientos.dominio;

import java.util.Objects;
import java.util.UUID;

/**
 * Comercio donde compra la persona, con la categoría de gasto que se propone a las líneas de sus
 * compras. Cambiar esa categoría no modifica los gastos ya registrados.
 *
 * @param nombre      nombre tal como lo escribió la persona, sin espacios sobrantes
 * @param categoriaId categoría de gasto por defecto
 * @param version     contador de cambios para el control de concurrencia optimista
 */
public record Comercio(UUID id, String nombre, UUID categoriaId, long version) {

    public static final int LARGO_MAXIMO_DEL_NOMBRE = 100;

    public Comercio {
        Objects.requireNonNull(id, "El identificador es obligatorio");
        Objects.requireNonNull(categoriaId, "La categoría del comercio es obligatoria");
        nombre = Importes.texto(nombre, LARGO_MAXIMO_DEL_NOMBRE, "El nombre del comercio");
        if (version < 0) {
            throw new IllegalArgumentException("La versión no puede ser negativa");
        }
    }

    /** Devuelve una copia con otra categoría por defecto. */
    public Comercio conCategoria(UUID nuevaCategoria) {
        return new Comercio(id, nombre, nuevaCategoria, version);
    }
}
