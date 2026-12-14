package com.smartkash.asistente.resumenes.dominio;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Comprobación de los importes que llegan de fuera del servicio. */
final class Importes {

    private static final int DECIMALES = 2;

    private Importes() {
    }

    /**
     * Devuelve el importe con dos decimales, sin redondear nunca.
     *
     * @throws IllegalArgumentException si falta, es negativo o tiene más de dos decimales
     */
    static BigDecimal conDosDecimales(BigDecimal valor, String campo) {
        if (valor == null || valor.signum() < 0) {
            throw new IllegalArgumentException(campo + ": es obligatorio y no puede ser negativo");
        }
        try {
            return valor.setScale(DECIMALES, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException error) {
            throw new IllegalArgumentException(campo + ": admite como máximo dos decimales");
        }
    }
}
