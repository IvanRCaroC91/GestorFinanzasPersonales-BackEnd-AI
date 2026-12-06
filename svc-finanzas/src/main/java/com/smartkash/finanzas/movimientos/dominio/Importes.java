package com.smartkash.finanzas.movimientos.dominio;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/**
 * Normalización de importes y cantidades: decimales exactos, positivos y dentro de los máximos
 * que admite la base de datos.
 */
final class Importes {

    static final int DECIMALES_DEL_DINERO = 2;
    static final BigDecimal MAXIMO = new BigDecimal("999999999999.99");
    static final int DECIMALES_DE_LA_CANTIDAD = 3;
    static final int DIGITOS_ENTEROS_DE_LA_CANTIDAD = 9;

    private Importes() {
    }

    /**
     * Devuelve el importe con dos decimales.
     *
     * @throws IllegalArgumentException si tiene más de dos decimales, no es positivo o supera el máximo
     */
    static BigDecimal dinero(BigDecimal valor, String campo) {
        BigDecimal normalizado = conEscala(valor, DECIMALES_DEL_DINERO, campo);
        if (normalizado.compareTo(MAXIMO) > 0) {
            throw new IllegalArgumentException(campo + " admite como máximo 999.999.999.999,99");
        }
        return normalizado;
    }

    /**
     * Devuelve la cantidad con tres decimales.
     *
     * @throws IllegalArgumentException si tiene más de tres decimales, no es positiva o es demasiado grande
     */
    static BigDecimal cantidad(BigDecimal valor) {
        BigDecimal normalizada = conEscala(valor, DECIMALES_DE_LA_CANTIDAD, "La cantidad");
        if (normalizada.precision() - normalizada.scale() > DIGITOS_ENTEROS_DE_LA_CANTIDAD) {
            throw new IllegalArgumentException(
                    "La cantidad admite como máximo " + DIGITOS_ENTEROS_DE_LA_CANTIDAD + " dígitos enteros");
        }
        return normalizada;
    }

    private static BigDecimal conEscala(BigDecimal valor, int decimales, String campo) {
        Objects.requireNonNull(valor, campo + " es obligatorio");
        BigDecimal conDecimales;
        try {
            conDecimales = valor.setScale(decimales, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException error) {
            throw new IllegalArgumentException(campo + " admite como máximo " + decimales + " decimales");
        }
        if (conDecimales.signum() <= 0) {
            throw new IllegalArgumentException(campo + " debe ser mayor que cero");
        }
        return conDecimales;
    }

    /** Quita los espacios sobrantes y exige entre 1 y {@code maximo} caracteres. */
    static String texto(String valor, int maximo, String campo) {
        Objects.requireNonNull(valor, campo + " es obligatorio");
        String limpio = valor.strip();
        if (limpio.isEmpty() || limpio.length() > maximo) {
            throw new IllegalArgumentException(campo + " debe tener entre 1 y " + maximo + " caracteres");
        }
        return limpio;
    }
}
