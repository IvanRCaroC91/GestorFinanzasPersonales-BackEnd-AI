package com.smartkash.finanzas.sugerencias.dominio;

/**
 * Tipo del movimiento que se quiere clasificar. Decide entre qué categorías se elige: un ingreso
 * solo puede recibir categorías de ingreso y un gasto solo categorías de gasto.
 */
public enum TipoDeMovimiento {

    /** Dinero que entra. */
    INGRESO,
    /** Dinero que sale. */
    GASTO
}
