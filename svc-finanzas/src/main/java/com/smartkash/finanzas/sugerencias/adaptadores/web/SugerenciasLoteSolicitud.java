package com.smartkash.finanzas.sugerencias.adaptadores.web;

import com.smartkash.finanzas.sugerencias.aplicacion.SugerirCategorias;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * Cuerpo de la solicitud de sugerencias en lote.
 *
 * @param elementos entre 1 y 50 elementos; ninguno puede ser nulo
 */
record SugerenciasLoteSolicitud(
        @NotNull(message = "Los elementos son obligatorios")
        @Size(min = 1, max = SugerirCategorias.MAXIMO_POR_LOTE,
                message = "El lote debe tener entre 1 y " + SugerirCategorias.MAXIMO_POR_LOTE + " elementos")
        List<@NotNull(message = "El elemento no puede ser nulo") @Valid ElementoSugerenciaSolicitud> elementos) {
}
