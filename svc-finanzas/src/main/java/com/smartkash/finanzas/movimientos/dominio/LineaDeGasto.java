package com.smartkash.finanzas.movimientos.dominio;

import java.math.BigDecimal;
import java.util.Objects;
import java.util.UUID;

/**
 * Producto de un gasto con su propia categoría de gasto.
 *
 * @param numero     posición dentro del gasto, desde 1
 * @param cantidad   unidades compradas, con hasta tres decimales
 * @param valorTotal valor de la línea con impuestos incluidos
 */
public record LineaDeGasto(UUID id, int numero, String descripcion, BigDecimal cantidad,
                           BigDecimal valorTotal, UUID categoriaId) {

    public static final int LARGO_MAXIMO_DE_LA_DESCRIPCION = 200;

    /** Forma de la cantidad: hasta 9 dígitos enteros y 3 decimales. */
    public static final int DIGITOS_ENTEROS_DE_LA_CANTIDAD = Importes.DIGITOS_ENTEROS_DE_LA_CANTIDAD;
    public static final int DECIMALES_DE_LA_CANTIDAD = Importes.DECIMALES_DE_LA_CANTIDAD;

    public LineaDeGasto {
        Objects.requireNonNull(id, "El identificador es obligatorio");
        Objects.requireNonNull(categoriaId, "La categoría de la línea es obligatoria");
        if (numero < 1) {
            throw new IllegalArgumentException("El número de línea empieza en 1");
        }
        descripcion = Importes.texto(descripcion, LARGO_MAXIMO_DE_LA_DESCRIPCION, "La descripción de la línea");
        cantidad = Importes.cantidad(cantidad);
        valorTotal = Importes.dinero(valorTotal, "El valor de la línea");
    }
}
