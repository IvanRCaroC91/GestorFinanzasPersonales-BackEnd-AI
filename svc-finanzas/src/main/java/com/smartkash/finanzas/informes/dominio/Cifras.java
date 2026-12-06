package com.smartkash.finanzas.informes.dominio;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/**
 * Normalización de importes y cálculo de porcentajes con dos decimales y redondeo HALF_UP.
 */
final class Cifras {

    static final int DECIMALES = 2;
    static final BigDecimal CIEN = BigDecimal.valueOf(100);

    private Cifras() {
    }

    /**
     * Devuelve el importe con dos decimales.
     *
     * @throws IllegalArgumentException si es negativo o tiene más de dos decimales
     */
    static BigDecimal dinero(BigDecimal valor, String campo) {
        Objects.requireNonNull(valor, campo + " es obligatorio");
        if (valor.signum() < 0) {
            throw new IllegalArgumentException(campo + " no puede ser negativo");
        }
        try {
            return valor.setScale(DECIMALES, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException error) {
            throw new IllegalArgumentException(campo + " admite como máximo dos decimales");
        }
    }

    /** {@code parte / todo × 100}, con dos decimales. {@code todo} debe ser mayor que cero. */
    static BigDecimal porcentaje(BigDecimal parte, BigDecimal todo) {
        return parte.multiply(CIEN).divide(todo, DECIMALES, RoundingMode.HALF_UP);
    }
}
