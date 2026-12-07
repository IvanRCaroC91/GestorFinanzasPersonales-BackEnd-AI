package com.smartkash.finanzas.metas.adaptadores.web;

import com.smartkash.finanzas.metas.dominio.Meta;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Cuerpo de la solicitud para crear una meta. Lo aportado, el progreso y el estado los calcula
 * el servidor: si llegan, el cuerpo se rechaza por traer campos no admitidos.
 */
record CrearMetaSolicitud(
        @NotBlank(message = "El nombre es obligatorio")
        @Size(max = Meta.LARGO_MAXIMO_DEL_NOMBRE,
                message = "El nombre admite como máximo " + Meta.LARGO_MAXIMO_DEL_NOMBRE + " caracteres")
        String nombre,

        @NotNull(message = "El objetivo es obligatorio")
        @Positive(message = "El objetivo debe ser mayor que cero")
        @Digits(integer = Meta.DIGITOS_ENTEROS, fraction = Meta.DECIMALES,
                message = "El objetivo admite como máximo " + Meta.DIGITOS_ENTEROS + " dígitos enteros y "
                        + Meta.DECIMALES + " decimales")
        BigDecimal objetivo,

        @NotNull(message = "La fecha objetivo es obligatoria")
        LocalDate fechaObjetivo) {
}
