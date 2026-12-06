package com.smartkash.finanzas.informes.dominio;

import java.math.BigDecimal;
import java.util.Objects;
import java.util.UUID;

/**
 * Gasto del mes en una categoría, calculado desde las líneas de los gastos efectivos.
 *
 * @param color             color de la categoría o {@code null}
 * @param icono             ícono de la categoría o {@code null}
 * @param numeroMovimientos gastos distintos con al menos una línea de la categoría
 * @param limite            presupuesto del mes o {@code null} si no tiene
 */
public record GastoDeCategoria(UUID categoriaId, String nombre, String color, String icono, BigDecimal total,
                               long numeroMovimientos, BigDecimal limite) {

    public GastoDeCategoria {
        Objects.requireNonNull(categoriaId, "La categoría es obligatoria");
        Objects.requireNonNull(nombre, "El nombre es obligatorio");
        total = Cifras.dinero(total, "El total");
        if (numeroMovimientos < 0) {
            throw new IllegalArgumentException("El número de movimientos no puede ser negativo");
        }
        if (limite != null) {
            limite = Cifras.dinero(limite, "El límite");
        }
    }

    /** Total sobre límite por cien, con dos decimales; {@code null} si no hay presupuesto. */
    public BigDecimal porcentajeUsado() {
        return limite == null || limite.signum() == 0 ? null : Cifras.porcentaje(total, limite);
    }
}
