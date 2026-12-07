package com.smartkash.finanzas.metas.dominio;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/** Validación común de los importes de las metas: dos decimales y hasta doce dígitos enteros. */
final class Dinero {

    static final int DECIMALES = 2;
    static final int DIGITOS_ENTEROS = 12;

    private Dinero() {
    }

    /**
     * Devuelve el importe con dos decimales.
     *
     * @throws IllegalArgumentException si falta, tiene más de dos decimales o más de doce dígitos enteros
     */
    static BigDecimal conDosDecimales(BigDecimal valor, String campo) {
        Objects.requireNonNull(valor, campo + " es obligatorio");
        BigDecimal ajustado;
        try {
            ajustado = valor.setScale(DECIMALES, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException error) {
            throw new IllegalArgumentException(campo + " admite como máximo " + DECIMALES + " decimales", error);
        }
        if (ajustado.precision() - ajustado.scale() > DIGITOS_ENTEROS) {
            throw new IllegalArgumentException(campo + " admite como máximo " + DIGITOS_ENTEROS + " dígitos enteros");
        }
        return ajustado;
    }

    /** Como {@link #conDosDecimales}, y además exige que sea mayor que cero. */
    static BigDecimal positivo(BigDecimal valor, String campo) {
        BigDecimal ajustado = conDosDecimales(valor, campo);
        if (ajustado.signum() <= 0) {
            throw new IllegalArgumentException(campo + " debe ser mayor que cero");
        }
        return ajustado;
    }
}
