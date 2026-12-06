package com.smartkash.finanzas.movimientos.adaptadores.web;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

import java.util.UUID;

/**
 * Cuerpo de la solicitud para cambiar la categoría por defecto de un comercio.
 * La versión es la que el cliente recibió al leerlo y permite detectar ediciones concurrentes.
 */
record CambiarCategoriaDeComercioSolicitud(
        @NotNull(message = "La categoría es obligatoria")
        UUID categoriaId,

        @NotNull(message = "La versión es obligatoria")
        @PositiveOrZero(message = "La versión no puede ser negativa")
        Long version) {
}
