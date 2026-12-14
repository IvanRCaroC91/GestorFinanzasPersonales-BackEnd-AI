package com.smartkash.asistente.resumenes.dominio;

import java.math.BigDecimal;
import java.util.Objects;
import java.util.UUID;

/**
 * Gasto de un mes en una categoría.
 *
 * @param categoriaId identificador con el que se compara la misma categoría entre meses
 * @param nombre      nombre de la categoría
 * @param total       gasto del mes, con dos decimales
 */
public record GastoDeCategoria(UUID categoriaId, String nombre, BigDecimal total) {

    /** Comprueba que no falte ningún dato y que el total sea válido. */
    public GastoDeCategoria {
        Objects.requireNonNull(categoriaId, "La categoría es obligatoria");
        Objects.requireNonNull(nombre, "El nombre es obligatorio");
        total = Importes.conDosDecimales(total, "Total");
    }
}
