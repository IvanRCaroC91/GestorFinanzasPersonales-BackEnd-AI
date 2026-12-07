package com.smartkash.finanzas.presupuestos.dominio;

/** Se pidió copiar los presupuestos de un mes sobre ese mismo mes. */
public class MesesDeCopiaIguales extends RuntimeException {

    public MesesDeCopiaIguales() {
        super("El mes de origen y el de destino deben ser distintos.");
    }
}
