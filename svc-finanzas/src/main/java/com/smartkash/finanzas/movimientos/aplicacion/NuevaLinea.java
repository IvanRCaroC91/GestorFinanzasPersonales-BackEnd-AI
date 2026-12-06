package com.smartkash.finanzas.movimientos.aplicacion;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Producto de un gasto nuevo.
 *
 * @param cantidad    {@code null} equivale a 1
 * @param categoriaId {@code null} usa la categoría por defecto del comercio
 */
public record NuevaLinea(String descripcion, BigDecimal cantidad, BigDecimal valorTotal, UUID categoriaId) {
}
