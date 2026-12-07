package com.smartkash.finanzas.sugerencias.dominio;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/**
 * Datos de un movimiento o de una línea de factura cuya categoría se quiere sugerir. Llegan del
 * cliente y nunca se guardan.
 *
 * @param descripcion texto libre del movimiento, sin espacios sobrantes (1 a 500 caracteres)
 * @param comercio    nombre del comercio tal como lo escribe el usuario, o {@code null}
 * @param nit         NIT del emisor de la factura, o {@code null}; se reserva para las reglas por NIT
 * @param importe     importe exacto, positivo y con dos decimales
 * @param tipo        tipo del movimiento, que limita las categorías posibles
 */
public record ConsultaDeSugerencia(String descripcion, String comercio, String nit, BigDecimal importe,
                                   TipoDeMovimiento tipo) {

    public static final int LARGO_MAXIMO_DE_LA_DESCRIPCION = 500;
    public static final int LARGO_MAXIMO_DEL_COMERCIO = 100;
    public static final int LARGO_MAXIMO_DEL_NIT = 20;
    public static final BigDecimal IMPORTE_MAXIMO = new BigDecimal("999999999999.99");

    public ConsultaDeSugerencia {
        Objects.requireNonNull(tipo, "El tipo es obligatorio");
        descripcion = Textos.obligatorio(descripcion, LARGO_MAXIMO_DE_LA_DESCRIPCION, "La descripción");
        comercio = Textos.opcional(comercio, LARGO_MAXIMO_DEL_COMERCIO, "El comercio");
        nit = Textos.opcional(nit, LARGO_MAXIMO_DEL_NIT, "El NIT");
        importe = importeValido(importe);
    }

    private static BigDecimal importeValido(BigDecimal importe) {
        Objects.requireNonNull(importe, "El importe es obligatorio");
        BigDecimal conDosDecimales;
        try {
            conDosDecimales = importe.setScale(2, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException error) {
            throw new IllegalArgumentException("El importe admite como máximo 2 decimales", error);
        }
        if (conDosDecimales.signum() <= 0 || conDosDecimales.compareTo(IMPORTE_MAXIMO) > 0) {
            throw new IllegalArgumentException("El importe debe ser mayor que cero y como máximo 999.999.999.999,99");
        }
        return conDosDecimales;
    }
}
