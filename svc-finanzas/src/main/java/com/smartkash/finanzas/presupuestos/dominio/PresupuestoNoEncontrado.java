package com.smartkash.finanzas.presupuestos.dominio;

/**
 * Indica que el presupuesto no existe o pertenece a otro usuario.
 */
public class PresupuestoNoEncontrado extends RuntimeException {

    public PresupuestoNoEncontrado() {
        super("No encontramos ese presupuesto.");
    }
}