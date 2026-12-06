package com.smartkash.finanzas.presupuestos.adaptadores.web;

import com.smartkash.finanzas.presupuestos.dominio.Presupuesto;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.UUID;

/**
 * Cuerpo de la solicitud para definir un presupuesto.
 * Rechaza campos desconocidos y valida la forma de los datos antes del caso de uso.
 */
record CrearPresupuestoSolicitud(
        @NotNull(message = "La categoría es obligatoria")
        UUID categoriaId,

        @NotNull(message = "El mes es obligatorio")
        YearMonth mes,

        @NotNull(message = "El límite es obligatorio")
        @Positive(message = "El límite debe ser mayor que cero")
        @Digits(integer = Presupuesto.DIGITOS_ENTEROS_DEL_LIMITE, fraction = Presupuesto.DECIMALES_DEL_LIMITE,
                message = "El límite admite como máximo " + Presupuesto.DIGITOS_ENTEROS_DEL_LIMITE
                        + " dígitos enteros y " + Presupuesto.DECIMALES_DEL_LIMITE + " decimales")
        BigDecimal limite) {
}
