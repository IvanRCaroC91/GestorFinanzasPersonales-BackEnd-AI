package com.smartkash.finanzas.categorias.dominio;

/**
 * Aviso de que la categoría pedida no está entre las de la persona.
 *
 * <p>Regla de seguridad: "no existe" y "es de otra persona" dan exactamente la misma
 * excepción, para que nadie pueda averiguar identificadores ajenos probando.</p>
 */
public class CategoriaNoEncontrada extends RuntimeException {

    /** Mensaje pensado para la persona, sin datos internos. */
    public CategoriaNoEncontrada() {
        super("No encontramos esa categoría.");
    }
}