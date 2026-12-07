package com.smartkash.finanzas.presupuestos.adaptadores.web;

import com.smartkash.finanzas.presupuestos.dominio.CopiaDePresupuestos;
import jakarta.validation.constraints.NotNull;

import java.time.YearMonth;

/** Cuerpo de la solicitud para copiar los presupuestos de un mes a otro. */
record CopiaDePresupuestosSolicitud(
        @NotNull(message = "El mes de origen es obligatorio")
        YearMonth mesOrigen,

        @NotNull(message = "El mes de destino es obligatorio")
        YearMonth mesDestino) {

    /** Convierte la solicitud, ya validada, en la copia del dominio. */
    CopiaDePresupuestos comoCopia() {
        return new CopiaDePresupuestos(mesOrigen, mesDestino);
    }
}
