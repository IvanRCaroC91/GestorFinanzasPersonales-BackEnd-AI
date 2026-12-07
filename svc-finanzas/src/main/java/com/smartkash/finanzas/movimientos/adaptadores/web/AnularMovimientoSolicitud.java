package com.smartkash.finanzas.movimientos.adaptadores.web;

import com.smartkash.finanzas.movimientos.dominio.Movimiento;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Cuerpo de la solicitud para anular un movimiento: solo el motivo, obligatorio.
 */
record AnularMovimientoSolicitud(
        @NotBlank(message = "El motivo es obligatorio")
        @Size(max = Movimiento.LARGO_MAXIMO_DEL_MOTIVO,
                message = "El motivo admite como máximo " + Movimiento.LARGO_MAXIMO_DEL_MOTIVO + " caracteres")
        String motivo) {
}
