package com.smartkash.finanzas.movimientos.puertos;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/**
 * Gasto efectivo de un mes en un comercio y número de compras que lo forman.
 */
public record TotalDelMes(BigDecimal total, long numeroMovimientos) {

    /** Mes sin compras. */
    public static final TotalDelMes CERO = new TotalDelMes(BigDecimal.ZERO, 0);

    public TotalDelMes {
        total = Objects.requireNonNull(total, "El total es obligatorio").setScale(2, RoundingMode.UNNECESSARY);
        if (total.signum() < 0 || numeroMovimientos < 0) {
            throw new IllegalArgumentException("El total y el número de compras no pueden ser negativos");
        }
    }
}
