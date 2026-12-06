package com.smartkash.finanzas.presupuestos.dominio;

/**
 * Indica que se intentó presupuestar una categoría que no es de gasto.
 */
public class CategoriaNoEsDeGasto extends RuntimeException {

    public CategoriaNoEsDeGasto() {
        super("Solo se pueden presupuestar categorías de gasto.");
    }
}