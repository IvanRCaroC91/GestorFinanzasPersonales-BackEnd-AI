package com.smartkash.finanzas.categorias.dominio;

/**
 * Clases de categoría.
 *
 * <p>Qué es un {@code enum}: una lista cerrada de valores. No puede existir un tipo que no
 * esté aquí, y el compilador lo comprueba.</p>
 *
 * <p>El orden en que se escriben importa: Java compara los valores por su posición, y así el
 * listado muestra primero los ingresos.</p>
 */

public enum TipoDeCategoria {

    /** Dinero que ingresa */
    INGRESO,
    /** Dinero que sale */
    GASTO
}
