package com.smartkash.finanzas.sugerencias.dominio;

import java.util.Objects;

/**
 * Resultado de un elemento del lote, con la misma clave que envió el cliente.
 *
 * @param clave      clave del elemento
 * @param sugerencia sugerencia obtenida para ese elemento
 */
public record SugerenciaDeElemento(String clave, Sugerencia sugerencia) {

    public SugerenciaDeElemento {
        Objects.requireNonNull(clave, "La clave es obligatoria");
        Objects.requireNonNull(sugerencia, "La sugerencia es obligatoria");
    }
}
