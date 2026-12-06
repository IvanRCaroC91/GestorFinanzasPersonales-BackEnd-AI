package com.smartkash.finanzas.movimientos.aplicacion;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Datos de un gasto nuevo.
 *
 * @param comercio            nombre del comercio; si no existe, se crea
 * @param categoriaComercioId categoría por defecto del comercio nuevo; se ignora si ya existe
 * @param descripcion         opcional; si falta se usa el nombre del comercio
 * @param notas               opcionales
 */
public record NuevoGasto(LocalDate fecha, String comercio, UUID categoriaComercioId, String descripcion,
                         String notas, List<NuevaLinea> lineas) {
}
