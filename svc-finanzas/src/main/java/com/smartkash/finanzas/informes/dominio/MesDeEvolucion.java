package com.smartkash.finanzas.informes.dominio;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.Objects;

/**
 * Un punto de la evolución: ingresos y gastos efectivos de un mes.
 *
 * @param sinRegistros {@code true} si el mes no tiene ningún movimiento efectivo
 */
public record MesDeEvolucion(YearMonth mes, BigDecimal ingresos, BigDecimal gastos, boolean sinRegistros) {

    public MesDeEvolucion {
        Objects.requireNonNull(mes, "El mes es obligatorio");
        ingresos = Cifras.dinero(ingresos, "Los ingresos");
        gastos = Cifras.dinero(gastos, "Los gastos");
    }
}
