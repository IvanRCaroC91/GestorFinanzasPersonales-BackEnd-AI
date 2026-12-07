package com.smartkash.finanzas.informes.adaptadores.web;

import com.smartkash.finanzas.informes.dominio.Evolucion;
import com.smartkash.finanzas.informes.dominio.MesDeEvolucion;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;

/**
 * Representación de la evolución de doce meses en las respuestas de la API. Una variación nula
 * significa «sin datos» para comparar.
 */
record EvolucionRespuesta(List<Mes> meses, BigDecimal variacionMesAnterior, BigDecimal variacionPromedio3Meses) {

    /** Un punto de la serie. */
    record Mes(YearMonth mes, BigDecimal ingresos, BigDecimal gastos, boolean sinRegistros) {

        static Mes de(MesDeEvolucion mes) {
            return new Mes(mes.mes(), mes.ingresos(), mes.gastos(), mes.sinRegistros());
        }
    }

    /** Convierte la evolución del dominio en su representación pública. */
    static EvolucionRespuesta de(Evolucion evolucion) {
        return new EvolucionRespuesta(evolucion.meses().stream().map(Mes::de).toList(),
                evolucion.variacionMesAnterior(), evolucion.variacionPromedio3Meses());
    }
}
