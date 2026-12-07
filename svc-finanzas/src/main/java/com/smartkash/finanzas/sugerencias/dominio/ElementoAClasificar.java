package com.smartkash.finanzas.sugerencias.dominio;

import java.util.Objects;

/**
 * Elemento de un lote de sugerencias, por ejemplo una línea de factura.
 *
 * @param clave    identificador que elige el cliente para reconocer el resultado (1 a 40 caracteres)
 * @param consulta datos que se quieren clasificar
 */
public record ElementoAClasificar(String clave, ConsultaDeSugerencia consulta) {

    public static final int LARGO_MAXIMO_DE_LA_CLAVE = 40;

    public ElementoAClasificar {
        clave = Textos.obligatorio(clave, LARGO_MAXIMO_DE_LA_CLAVE, "La clave");
        Objects.requireNonNull(consulta, "La consulta es obligatoria");
    }
}
