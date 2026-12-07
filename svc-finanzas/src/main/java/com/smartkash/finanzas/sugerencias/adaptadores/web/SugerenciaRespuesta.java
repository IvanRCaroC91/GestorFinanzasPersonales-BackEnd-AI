package com.smartkash.finanzas.sugerencias.adaptadores.web;

import com.smartkash.finanzas.sugerencias.dominio.OrigenDeSugerencia;
import com.smartkash.finanzas.sugerencias.dominio.Sugerencia;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Sugerencia de categoría en las respuestas de la API. El motivo interno no se expone.
 *
 * @param categoriaId categoría sugerida, o {@code null} si el origen es {@code NINGUNA}
 * @param origen      de dónde sale la sugerencia
 * @param confianza   entre 0 y 1 con dos decimales, o {@code null} si el origen es {@code NINGUNA}
 */
record SugerenciaRespuesta(UUID categoriaId, OrigenDeSugerencia origen, BigDecimal confianza) {

    /** Convierte la sugerencia del dominio en su representación pública. */
    static SugerenciaRespuesta de(Sugerencia sugerencia) {
        return new SugerenciaRespuesta(sugerencia.categoriaId(), sugerencia.origen(), sugerencia.confianza());
    }
}
