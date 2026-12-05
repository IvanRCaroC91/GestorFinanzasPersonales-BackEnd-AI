package com.smartkash.finanzas.categorias.dominio;

import java.util.Objects;
import java.util.UUID;

/**
 * Categoría con la que la persona clasifica sus ingresos o sus gastos.
 *
 * <p>Qué es un {@code record}: una clase para datos que no cambian. Java crea solo el
 * constructor, los accesos ({@code nombre()}, {@code tipo()}) y la comparación.</p>
 *
 * <p>El constructor compacto valida los datos, así que no puede existir una categoría
 * inválida en ningún punto del programa.</p>
 *
 * @param id      identificador de la categoría
 * @param tipo    si clasifica ingresos o gastos
 * @param nombre  nombre visible, sin espacios sobrantes
 * @param version cantidad de cambios guardados; la usa el bloqueo optimista
 */

public record Categoria(UUID id, TipoDeCategoria tipo, String nombre, long version) {

    public static final int LARGO_MAXIMO_DEL_NOMBRE = 50;

    public Categoria{
        Objects.requireNonNull(id, "El identificador es obligatorio");
        Objects.requireNonNull(tipo, "El tipo es obligatorio");
        Objects.requireNonNull(nombre, "El nombre es obligatorio");

        nombre = nombre.strip();
        if(nombre.isEmpty() || nombre.length() > LARGO_MAXIMO_DEL_NOMBRE){
            throw new IllegalArgumentException("El nombre debe tener entre 1 y "+LARGO_MAXIMO_DEL_NOMBRE+" caracteres");
        }

        if (version < 0) {
            throw new IllegalArgumentException("La versión no puede ser negativa");
        }
    }

    /**
     * Devuelve una copia con otro nombre. La original no cambia.
     *
     * @param nuevoNombre nombre de la copia; se valida igual que al crear
     * @return la categoría renombrada
     */

    public Categoria renombrar(String nuevoNombre){
        return new Categoria(id, tipo, nuevoNombre, version);
    }
}
