package com.smartkash.finanzas.movimientos.dominio;

/**
 * Indica que el movimiento no existe o pertenece a otro usuario.
 */
public class MovimientoNoEncontrado extends RuntimeException {

    public MovimientoNoEncontrado() {
        super("No encontramos ese movimiento.");
    }
}
