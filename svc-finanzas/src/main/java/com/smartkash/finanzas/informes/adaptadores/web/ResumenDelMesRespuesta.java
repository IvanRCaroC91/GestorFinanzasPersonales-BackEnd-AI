package com.smartkash.finanzas.informes.adaptadores.web;

import com.smartkash.finanzas.informes.dominio.ResumenDelMes;

import java.math.BigDecimal;
import java.time.YearMonth;

/**
 * Representación del resumen del mes en las respuestas de la API. Los campos que dependen de
 * las deudas van nulos cuando no se conocen, y {@code datosDeudasDisponibles} lo indica.
 */
record ResumenDelMesRespuesta(YearMonth mes, BigDecimal ingresos, BigDecimal gastos, BigDecimal balance,
                              BigDecimal saldoCalculadoTotal, BigDecimal disponibleTrasCompromisos,
                              BigDecimal cuotasPendientesMes, BigDecimal recurrentesPendientesMes,
                              boolean datosDeudasDisponibles, boolean sinDatos) {

    /** Convierte el resumen del dominio en su representación pública. */
    static ResumenDelMesRespuesta de(ResumenDelMes resumen) {
        return new ResumenDelMesRespuesta(resumen.mes(), resumen.ingresos(), resumen.gastos(), resumen.balance(),
                resumen.saldoCalculadoTotal(), resumen.disponibleTrasCompromisos(), resumen.cuotasPendientes(),
                resumen.recurrentesPendientes(), resumen.datosDeudasDisponibles(), resumen.sinDatos());
    }
}
