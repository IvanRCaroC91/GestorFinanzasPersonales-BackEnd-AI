package com.smartkash.finanzas.categorias.aplicacion;

/**
 * Cambios pedidos sobre una categoría. Cada campo vale {@code null} cuando no se cambia.
 *
 * @param nombre  nombre nuevo, o {@code null}
 * @param color   color nuevo {@code #RRGGBB}, o {@code null}
 * @param icono   ícono nuevo, o {@code null}
 * @param version versión de la categoría que la persona leyó
 */
public record CambiosDeCategoria(String nombre, String color, String icono, long version) {
}
