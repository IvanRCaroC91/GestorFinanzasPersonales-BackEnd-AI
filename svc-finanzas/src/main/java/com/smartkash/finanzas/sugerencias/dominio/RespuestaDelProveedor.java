package com.smartkash.finanzas.sugerencias.dominio;

import java.math.BigDecimal;
import java.util.Objects;
import java.util.UUID;

/**
 * Lo que responde el proveedor de IA, tal cual. No se valida al construirla porque viene de
 * fuera: la valida {@link OrdenDeClasificacion#interpretar} antes de convertirla en sugerencia.
 *
 * @param categoriaId categoría elegida por el proveedor
 * @param confianza   confianza declarada por el proveedor
 */
public record RespuestaDelProveedor(UUID categoriaId, BigDecimal confianza) {

    public RespuestaDelProveedor {
        Objects.requireNonNull(categoriaId, "La categoría es obligatoria");
        Objects.requireNonNull(confianza, "La confianza es obligatoria");
    }
}
