package com.smartkash.finanzas.movimientos.dominio;

/**
 * Indica que el comercio no existe o pertenece a otro usuario.
 */
public class ComercioNoEncontrado extends RuntimeException {

    public ComercioNoEncontrado() {
        super("No encontramos ese comercio.");
    }
}
