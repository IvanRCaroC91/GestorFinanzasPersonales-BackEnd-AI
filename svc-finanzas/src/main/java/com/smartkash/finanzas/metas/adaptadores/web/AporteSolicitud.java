package com.smartkash.finanzas.metas.adaptadores.web;

import com.smartkash.finanzas.metas.dominio.Aporte;
import com.smartkash.finanzas.metas.dominio.Meta;
import com.smartkash.finanzas.metas.dominio.TipoDeAporte;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Cuerpo de la solicitud para registrar un aporte o un retiro en una meta. */
record AporteSolicitud(
        @NotNull(message = "El tipo es obligatorio")
        TipoDeAporte tipo,

        @NotNull(message = "El importe es obligatorio")
        @Positive(message = "El importe debe ser mayor que cero")
        @Digits(integer = Meta.DIGITOS_ENTEROS, fraction = Meta.DECIMALES,
                message = "El importe admite como máximo " + Meta.DIGITOS_ENTEROS + " dígitos enteros y "
                        + Meta.DECIMALES + " decimales")
        BigDecimal importe,

        @NotNull(message = "La fecha es obligatoria")
        LocalDate fecha) {

    /** Convierte la solicitud, ya validada, en el aporte del dominio. */
    Aporte comoAporte() {
        return new Aporte(tipo, importe, fecha);
    }
}
