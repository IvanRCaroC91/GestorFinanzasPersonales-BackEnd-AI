package com.smartkash.finanzas.movimientos.dominio;

/**
 * Estado de un movimiento. Solo los efectivos suman en los totales.
 */
public enum EstadoDeMovimiento {
    EFECTIVO,
    PENDIENTE,
    ANULADO
}
