package com.smartkash.asistente.resumenes.adaptadores.web;

import jakarta.validation.constraints.NotNull;

import java.time.YearMonth;

/**
 * Cuerpo de la petición de resumen.
 *
 * @param mes mes a resumir, en formato {@code AAAA-MM}
 */
record ResumenSolicitud(@NotNull(message = "El mes es obligatorio") YearMonth mes) {
}
