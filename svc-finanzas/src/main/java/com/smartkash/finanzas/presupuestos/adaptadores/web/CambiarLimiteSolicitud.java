package com.smartkash.finanzas.presupuestos.adaptadores.web;

import com.smartkash.finanzas.presupuestos.dominio.Presupuesto;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;

import java.math.BigDecimal;

/**
 * Cuerpo de la solicitud para cambiar el límite de un presupuesto.
 * La versión es la que el cliente recibió al leerlo y permite detectar ediciones concurrentes.
 */
record CambiarLimiteSolicitud(
        @NotNull(message = "El límite es obligatorio")
        @Positive(message = "El límite debe ser mayor que cero")
        @Digits(integer = Presupuesto.DIGITOS_ENTEROS_DEL_LIMITE, fraction = Presupuesto.DECIMALES_DEL_LIMITE,
                message = "El límite admite como máximo " + Presupuesto.DIGITOS_ENTEROS_DEL_LIMITE
                        + " dígitos enteros y " + Presupuesto.DECIMALES_DEL_LIMITE + " decimales")
        BigDecimal limite,

        @NotNull(message = "La versión es obligatoria")
        @PositiveOrZero(message = "La versión no puede ser negativa")
        Long version) {
}
