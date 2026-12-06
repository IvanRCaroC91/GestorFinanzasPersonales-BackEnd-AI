package com.smartkash.finanzas.categorias.adaptadores.web;

import com.smartkash.finanzas.categorias.dominio.Categoria;
import com.smartkash.finanzas.categorias.dominio.TipoDeCategoria;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Cuerpo de la solicitud para crear una categoría.
 * Rechaza campos desconocidos y valida tipo, nombre, color e ícono antes de llegar al caso de uso.
 * El color y el ícono son opcionales.
 */
record CrearCategoriaSolicitud(
        @NotNull(message = "El tipo es obligatorio")
        TipoDeCategoria tipo,

        @NotBlank(message = "El nombre es obligatorio")
        @Size(max = Categoria.LARGO_MAXIMO_DEL_NOMBRE,
                message = "El nombre admite como máximo " + Categoria.LARGO_MAXIMO_DEL_NOMBRE + " caracteres")
        String nombre,

        @Pattern(regexp = Categoria.PATRON_DEL_COLOR, message = Categoria.MENSAJE_COLOR_INVALIDO)
        String color,

        @Pattern(regexp = Categoria.PATRON_DEL_ICONO, message = Categoria.MENSAJE_ICONO_INVALIDO)
        String icono) {
}