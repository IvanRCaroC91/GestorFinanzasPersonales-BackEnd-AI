package com.smartkash.finanzas.informes.dominio;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.Objects;

/**
 * Indicadores del mes de un vistazo: ingresos, gastos, balance, saldo y disponible tras
 * compromisos.
 *
 * <p>El disponible tras compromisos es el saldo calculado menos las cuotas de deuda pendientes
 * del mes y los recurrentes pendientes. Si no se conocen las cuotas, porque no se pudo consultar
 * el servicio de deudas, el disponible es {@code null}: un número sin las cuotas engañaría.</p>
 *
 * @param recurrentesPendientes gastos recurrentes del mes aún sin confirmar
 * @param cuotasPendientes      cuotas de deuda del mes aún sin pagar; {@code null} si no se conocen
 */
public record ResumenDelMes(CifrasDelMes cifras, BigDecimal recurrentesPendientes, BigDecimal cuotasPendientes) {

    public ResumenDelMes {
        Objects.requireNonNull(cifras, "Las cifras del mes son obligatorias");
        recurrentesPendientes = Cifras.dinero(recurrentesPendientes, "Los recurrentes pendientes");
        cuotasPendientes = cuotasPendientes == null ? null : Cifras.dinero(cuotasPendientes, "Las cuotas pendientes");
    }

    public YearMonth mes() {
        return cifras.mes();
    }

    public BigDecimal ingresos() {
        return cifras.ingresos();
    }

    public BigDecimal gastos() {
        return cifras.gastos();
    }

    /** Ingresos menos gastos; negativo si el mes cierra en déficit. */
    public BigDecimal balance() {
        return cifras.ingresos().subtract(cifras.gastos());
    }

    public BigDecimal saldoCalculadoTotal() {
        return cifras.saldoCalculadoTotal();
    }

    /** Indica si se conocen las cuotas de deuda del mes. */
    public boolean datosDeudasDisponibles() {
        return cuotasPendientes != null;
    }

    /** Saldo menos cuotas y recurrentes pendientes; {@code null} si no se conocen las cuotas. */
    public BigDecimal disponibleTrasCompromisos() {
        if (cuotasPendientes == null) {
            return null;
        }
        return cifras.saldoCalculadoTotal().subtract(cuotasPendientes).subtract(recurrentesPendientes);
    }

    /** Indica que el mes no tiene ningún movimiento efectivo, para mostrar el estado vacío. */
    public boolean sinDatos() {
        return cifras.registros() == 0;
    }
}
