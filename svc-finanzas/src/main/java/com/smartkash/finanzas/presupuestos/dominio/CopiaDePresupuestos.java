package com.smartkash.finanzas.presupuestos.dominio;

import java.time.YearMonth;
import java.util.Objects;

/**
 * Petición de copiar los presupuestos de un mes a otro. Solo se crean los que faltan en el
 * destino: los que ya existen se omiten y conservan su límite.
 *
 * @throws MesesDeCopiaIguales si origen y destino son el mismo mes
 */
public record CopiaDePresupuestos(YearMonth origen, YearMonth destino) {

    public CopiaDePresupuestos {
        Objects.requireNonNull(origen, "El mes de origen es obligatorio");
        Objects.requireNonNull(destino, "El mes de destino es obligatorio");
        if (origen.equals(destino)) {
            throw new MesesDeCopiaIguales();
        }
    }
}
