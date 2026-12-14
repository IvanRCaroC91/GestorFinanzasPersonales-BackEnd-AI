package com.smartkash.asistente.resumenes.dominio;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.Objects;

/**
 * Ingresos y gastos efectivos de un mes.
 *
 * @param mes      mes al que corresponden
 * @param ingresos suma de los ingresos, con dos decimales
 * @param gastos   suma de los gastos, con dos decimales
 */
public record MesDeEvolucion(YearMonth mes, BigDecimal ingresos, BigDecimal gastos) {

    /** Comprueba que no falte ningún dato y que los importes sean válidos. */
    public MesDeEvolucion {
        Objects.requireNonNull(mes, "El mes es obligatorio");
        ingresos = Importes.conDosDecimales(ingresos, "Ingresos");
        gastos = Importes.conDosDecimales(gastos, "Gastos");
    }
}
