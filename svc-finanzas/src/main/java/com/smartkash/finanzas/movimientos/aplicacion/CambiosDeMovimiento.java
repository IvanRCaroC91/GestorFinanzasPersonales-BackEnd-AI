package com.smartkash.finanzas.movimientos.aplicacion;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Datos de entrada para editar un movimiento. Un campo {@code null} conserva el valor actual.
 * Importe y categoría solo se admiten en un ingreso; comercio y líneas, solo en un gasto. Las
 * líneas enviadas sustituyen a todas las anteriores. Unas notas en blanco borran las actuales.
 *
 * @param version la que el cliente recibió al leer el movimiento
 */
public record CambiosDeMovimiento(BigDecimal importe, LocalDate fecha, UUID categoriaId, String descripcion,
                                  String comercio, List<NuevaLinea> lineas, String notas, long version) {
}
