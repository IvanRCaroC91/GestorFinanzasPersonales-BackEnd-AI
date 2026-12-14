package com.smartkash.asistente.clasificacion.adaptadores.web;

import com.smartkash.asistente.clasificacion.dominio.OrigenDeClasificacion;
import com.smartkash.asistente.clasificacion.dominio.ResultadoDeClasificacion;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Respuesta de la clasificación interna con IA.
 *
 * @param categoriaId categoría elegida, o {@code null} si el origen es {@code NINGUNA}
 * @param origen      {@code IA} o {@code NINGUNA}
 * @param confianza   confianza entre 0 y 1 con dos decimales, o {@code null} si es {@code NINGUNA}
 */
record ClasificacionRespuesta(UUID categoriaId, OrigenDeClasificacion origen, BigDecimal confianza) {

    static ClasificacionRespuesta de(ResultadoDeClasificacion resultado) {
        return new ClasificacionRespuesta(resultado.categoriaId(), resultado.origen(), resultado.confianza());
    }
}
