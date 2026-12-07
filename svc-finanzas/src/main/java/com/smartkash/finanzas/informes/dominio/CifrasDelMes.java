package com.smartkash.finanzas.informes.dominio;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.YearMonth;
import java.util.Objects;

/**
 * Cifras de un mes leídas de la base para el resumen.
 *
 * @param ingresos            suma de los ingresos efectivos del mes
 * @param gastos              suma de las líneas de los gastos efectivos del mes
 * @param registros           número de movimientos efectivos del mes, ingresos y gastos
 * @param saldoCalculadoTotal saldo calculado de las cuentas activas a hoy; puede ser negativo
 */
public record CifrasDelMes(YearMonth mes, BigDecimal ingresos, BigDecimal gastos, long registros,
                           BigDecimal saldoCalculadoTotal) {

    public CifrasDelMes {
        Objects.requireNonNull(mes, "El mes es obligatorio");
        ingresos = Cifras.dinero(ingresos, "Los ingresos");
        gastos = Cifras.dinero(gastos, "Los gastos");
        Objects.requireNonNull(saldoCalculadoTotal, "El saldo calculado es obligatorio");
        saldoCalculadoTotal = saldoCalculadoTotal.setScale(Cifras.DECIMALES, RoundingMode.UNNECESSARY);
        if (registros < 0) {
            throw new IllegalArgumentException("El número de registros no puede ser negativo");
        }
    }
}
