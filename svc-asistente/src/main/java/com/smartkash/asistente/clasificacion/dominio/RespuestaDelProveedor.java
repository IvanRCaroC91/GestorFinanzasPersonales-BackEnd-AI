package com.smartkash.asistente.clasificacion.dominio;

import java.math.BigDecimal;
import java.util.Objects;
import java.util.UUID;

/**
 * Respuesta sin validar del proveedor de IA: categoría elegida y confianza declarada.
 *
 * @param categoriaId identificador elegido de las candidatas
 * @param confianza   confianza declarada
 */
public record RespuestaDelProveedor(UUID categoriaId, BigDecimal confianza) {

    public RespuestaDelProveedor {
        Objects.requireNonNull(categoriaId, "La categoría es obligatoria");
        Objects.requireNonNull(confianza, "La confianza es obligatoria");
    }
}
