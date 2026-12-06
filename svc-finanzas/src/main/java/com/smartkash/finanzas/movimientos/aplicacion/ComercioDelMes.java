package com.smartkash.finanzas.movimientos.aplicacion;

import com.smartkash.finanzas.movimientos.dominio.Comercio;
import com.smartkash.finanzas.movimientos.puertos.TotalDelMes;

import java.util.Objects;

/**
 * Comercio con su gasto efectivo y su número de compras en un mes.
 */
public record ComercioDelMes(Comercio comercio, TotalDelMes delMes) {

    public ComercioDelMes {
        Objects.requireNonNull(comercio, "El comercio es obligatorio");
        Objects.requireNonNull(delMes, "El total del mes es obligatorio");
    }
}
