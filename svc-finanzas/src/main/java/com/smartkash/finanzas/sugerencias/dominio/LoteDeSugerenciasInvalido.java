package com.smartkash.finanzas.sugerencias.dominio;

/**
 * El lote de sugerencias está vacío o supera el máximo de elementos. La capa web lo traduce a una
 * respuesta 400 de validación.
 */
public class LoteDeSugerenciasInvalido extends RuntimeException {

    /** Crea el error con un mensaje apto para el usuario. */
    public LoteDeSugerenciasInvalido(String mensaje) {
        super(mensaje);
    }
}
