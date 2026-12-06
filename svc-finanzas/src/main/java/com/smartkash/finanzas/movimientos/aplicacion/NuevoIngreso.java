package com.smartkash.finanzas.movimientos.aplicacion;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Datos de un ingreso nuevo.
 *
 * @param notas opcionales
 */
public record NuevoIngreso(BigDecimal importe, LocalDate fecha, UUID categoriaId, String descripcion, String notas) {
}
