package com.smartkash.finanzas.categorias.adaptadores.web;

import com.smartkash.finanzas.categorias.dominio.Categoria;
import com.smartkash.finanzas.categorias.dominio.TipoDeCategoria;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Cuerpo de la solicitud para crear una categoría.
 * Rechaza campos desconocidos y valida tipo y nombre antes de llegar al caso de uso.
 */
record CrearCategoriaSolicitud(
        @NotNull(message = "El tipo es obligatorio")
        TipoDeCategoria tipo,

        @NotBlank(message = "El nombre es obligatorio")
        @Size(max = Categoria.LARGO_MAXIMO_DEL_NOMBRE,
                message = "El nombre admite como máximo " + Categoria.LARGO_MAXIMO_DEL_NOMBRE + " caracteres")
        String nombre) {
}