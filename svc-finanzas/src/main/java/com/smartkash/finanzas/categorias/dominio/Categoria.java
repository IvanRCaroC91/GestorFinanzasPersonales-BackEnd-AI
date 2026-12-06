package com.smartkash.finanzas.categorias.dominio;

import java.util.Objects;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Categoría con la que la persona clasifica sus ingresos o sus gastos.
 *
 * <p>Qué es un {@code record}: una clase para datos que no cambian. Java crea solo el
 * constructor, los accesos ({@code nombre()}, {@code tipo()}) y la comparación.</p>
 *
 * <p>El constructor compacto valida los datos, así que no puede existir una categoría
 * inválida en ningún punto del programa. El color y el ícono son opcionales: {@code null}
 * significa que el frontend usa su aspecto por defecto.</p>
 *
 * @param id      identificador de la categoría
 * @param tipo    si clasifica ingresos o gastos
 * @param nombre  nombre visible, sin espacios sobrantes
 * @param color   color {@code #RRGGBB}, o {@code null}
 * @param icono   código del ícono en la biblioteca del frontend, o {@code null}
 * @param version cantidad de cambios guardados; la usa el bloqueo optimista
 */
public record Categoria(UUID id, TipoDeCategoria tipo, String nombre, String color, String icono, long version) {

    public static final int LARGO_MAXIMO_DEL_NOMBRE = 50;
    public static final int LARGO_MAXIMO_DEL_ICONO = 30;

    /** Formato del color: almohadilla y seis dígitos hexadecimales. */
    public static final String PATRON_DEL_COLOR = "^#[0-9A-Fa-f]{6}$";

    /** Formato del ícono: letras, números, guiones y guiones bajos. */
    public static final String PATRON_DEL_ICONO = "^[A-Za-z0-9_-]{1," + LARGO_MAXIMO_DEL_ICONO + "}$";

    public static final String MENSAJE_COLOR_INVALIDO = "El color debe tener el formato #RRGGBB";
    public static final String MENSAJE_ICONO_INVALIDO =
            "El ícono debe tener entre 1 y 30 letras, números, guiones o guiones bajos";

    private static final Pattern COLOR = Pattern.compile(PATRON_DEL_COLOR);
    private static final Pattern ICONO = Pattern.compile(PATRON_DEL_ICONO);

    public Categoria {
        Objects.requireNonNull(id, "El identificador es obligatorio");
        Objects.requireNonNull(tipo, "El tipo es obligatorio");
        Objects.requireNonNull(nombre, "El nombre es obligatorio");

        nombre = nombre.strip();
        if (nombre.isEmpty() || nombre.length() > LARGO_MAXIMO_DEL_NOMBRE) {
            throw new IllegalArgumentException("El nombre debe tener entre 1 y " + LARGO_MAXIMO_DEL_NOMBRE + " caracteres");
        }
        if (color != null && !COLOR.matcher(color).matches()) {
            throw new IllegalArgumentException(MENSAJE_COLOR_INVALIDO);
        }
        if (icono != null) {
            icono = icono.strip();
            if (!ICONO.matcher(icono).matches()) {
                throw new IllegalArgumentException(MENSAJE_ICONO_INVALIDO);
            }
        }
        if (version < 0) {
            throw new IllegalArgumentException("La versión no puede ser negativa");
        }
    }

    /** Crea una categoría sin color ni ícono. */
    public Categoria(UUID id, TipoDeCategoria tipo, String nombre, long version) {
        this(id, tipo, nombre, null, null, version);
    }

    /**
     * Devuelve una copia con otro nombre. La original no cambia.
     *
     * @param nuevoNombre nombre de la copia; se valida igual que al crear
     * @return la categoría renombrada
     */
    public Categoria renombrar(String nuevoNombre) {
        return new Categoria(id, tipo, nuevoNombre, color, icono, version);
    }

    /** Devuelve una copia con otro color; se valida igual que al crear. */
    public Categoria conColor(String nuevoColor) {
        return new Categoria(id, tipo, nombre, nuevoColor, icono, version);
    }

    /** Devuelve una copia con otro ícono; se valida igual que al crear. */
    public Categoria conIcono(String nuevoIcono) {
        return new Categoria(id, tipo, nombre, color, nuevoIcono, version);
    }
}
