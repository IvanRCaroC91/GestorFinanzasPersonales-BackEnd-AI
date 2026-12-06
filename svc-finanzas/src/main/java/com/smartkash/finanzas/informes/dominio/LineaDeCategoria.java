package com.smartkash.finanzas.informes.dominio;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

/**
 * Producto comprado dentro de una categoría, con el gasto y el comercio al que pertenece.
 *
 * @param comercio nombre del comercio del gasto
 */
public record LineaDeCategoria(UUID movimientoId, LocalDate fecha, String comercio, String descripcion,
                               BigDecimal cantidad, BigDecimal valorTotal) {

    public LineaDeCategoria {
        Objects.requireNonNull(movimientoId, "El movimiento es obligatorio");
        Objects.requireNonNull(fecha, "La fecha es obligatoria");
        Objects.requireNonNull(descripcion, "La descripción es obligatoria");
        Objects.requireNonNull(cantidad, "La cantidad es obligatoria");
        valorTotal = Cifras.dinero(valorTotal, "El valor de la línea");
    }
}
