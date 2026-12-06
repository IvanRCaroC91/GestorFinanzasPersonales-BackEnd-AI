package com.smartkash.finanzas.movimientos.dominio;

/**
 * De dónde viene un movimiento. En el MVP todos son de carga manual.
 */
public enum OrigenDeMovimiento {
    MANUAL,
    RECURRENTE,
    DEUDA,
    FACTURA,
    TRANSFERENCIA
}
