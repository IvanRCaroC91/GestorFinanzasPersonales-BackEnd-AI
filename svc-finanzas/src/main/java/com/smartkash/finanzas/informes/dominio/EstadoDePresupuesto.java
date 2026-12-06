package com.smartkash.finanzas.informes.dominio;

/**
 * Situación de un presupuesto según el porcentaje ejecutado: por debajo del umbral, entre el
 * umbral y el 100 % (ambos incluidos) o por encima del 100 %.
 */
public enum EstadoDePresupuesto {
    OK,
    CERCA,
    EXCEDIDO
}
