package com.smartkash.finanzas.categorias.adaptadores.web;

import com.smartkash.finanzas.categorias.dominio.Categoria;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/**
 * Cuerpo de la solicitud para renombrar una categoría.
 * La versión es la que el cliente recibió al leerla y permite detectar ediciones concurrentes.
 */
record RenombrarCategoriaSolicitud(
        @NotBlank(message = "El nombre es obligatorio")
        @Size(max = Categoria.LARGO_MAXIMO_DEL_NOMBRE,
                message = "El nombre admite como máximo " + Categoria.LARGO_MAXIMO_DEL_NOMBRE + " caracteres")
        String nombre,

        @NotNull(message = "La versión es obligatoria")
        @PositiveOrZero(message = "La versión no puede ser negativa")
        Long version) {
}