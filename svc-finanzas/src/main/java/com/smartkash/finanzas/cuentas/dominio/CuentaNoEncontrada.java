package com.smartkash.finanzas.cuentas.dominio;

/**
 * Aviso de que la cuenta pedida no está entre las de la persona.
 *
 * <p>Cuándo se lanza: cuando se busca una cuenta por su identificador con el dueño del token y
 * no aparece. Eso pasa tanto si la cuenta no existe como si existe pero es de otra persona.</p>
 *
 * <p>Regla de seguridad: los dos casos dan exactamente la misma excepción, con el mismo
 * mensaje y sin el identificador. Si se distinguieran (por ejemplo, "no existe" frente a "no es
 * tuya"), alguien podría probar identificadores al azar y averiguar cuáles pertenecen a otras
 * personas. Por eso la búsqueda lleva el dueño en la propia consulta y nunca se comprueba
 * después.</p>
 *
 * <p>Por qué no habla de HTTP: el dominio solo sabe que la cuenta no está. La capa web decide
 * cómo mostrarlo a quien llama.</p>
 */
public class CuentaNoEncontrada extends RuntimeException {

    /** Crea el aviso con un mensaje pensado para la persona, sin datos internos. */
    public CuentaNoEncontrada() {
        super("No encontramos esa cuenta.");
    }
}
