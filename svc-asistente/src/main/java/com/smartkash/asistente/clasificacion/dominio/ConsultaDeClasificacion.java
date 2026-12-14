package com.smartkash.asistente.clasificacion.dominio;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Objects;

/**
 * Datos del movimiento a clasificar y lista de categorías candidatas del usuario.
 *
 * @param descripcion texto libre del movimiento (1 a 500 caracteres)
 * @param comercio    nombre del comercio, o {@code null}
 * @param importe     importe positivo con hasta dos decimales
 * @param tipo        tipo del movimiento
 * @param categorias  categorías candidatas entre las que elegir
 */
public record ConsultaDeClasificacion(String descripcion, String comercio, BigDecimal importe,
                                      TipoDeMovimiento tipo, List<CategoriaCandidata> categorias) {

    public static final int LARGO_MAXIMO_DE_LA_DESCRIPCION = 500;
    public static final int LARGO_MAXIMO_DEL_COMERCIO = 100;
    public static final BigDecimal IMPORTE_MAXIMO = new BigDecimal("999999999999.99");

    public ConsultaDeClasificacion {
        Objects.requireNonNull(tipo, "El tipo es obligatorio");
        Objects.requireNonNull(categorias, "Las categorías son obligatorias");
        descripcion = Textos.obligatorio(descripcion, LARGO_MAXIMO_DE_LA_DESCRIPCION, "La descripción");
        comercio = Textos.opcional(comercio, LARGO_MAXIMO_DEL_COMERCIO, "El comercio");
        importe = importeValido(importe);
        categorias = List.copyOf(categorias);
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
