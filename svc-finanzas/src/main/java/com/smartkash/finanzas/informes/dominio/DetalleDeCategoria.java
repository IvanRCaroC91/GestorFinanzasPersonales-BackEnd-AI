package com.smartkash.finanzas.informes.dominio;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Productos comprados en un mes dentro de una categoría.
 *
 * @param lineas del gasto más reciente al más antiguo
 */
public record DetalleDeCategoria(UUID categoriaId, YearMonth mes, List<LineaDeCategoria> lineas) {

    public DetalleDeCategoria {
        Objects.requireNonNull(categoriaId, "La categoría es obligatoria");
        Objects.requireNonNull(mes, "El mes es obligatorio");
        lineas = List.copyOf(Objects.requireNonNull(lineas, "Las líneas son obligatorias"));
    }

    /** Suma del valor de las líneas. */
    public BigDecimal total() {
        return lineas.stream().map(LineaDeCategoria::valorTotal).reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(Cifras.DECIMALES);
    }
}
