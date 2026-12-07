package com.smartkash.finanzas.sugerencias.adaptadores.web;

import com.smartkash.finanzas.sugerencias.dominio.OrigenDeSugerencia;
import com.smartkash.finanzas.sugerencias.dominio.SugerenciaDeElemento;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * Resultado de un lote de sugerencias: uno por elemento, en el mismo orden de la solicitud.
 *
 * @param resultados la sugerencia de cada elemento con su clave
 */
record SugerenciasLoteRespuesta(List<Resultado> resultados) {

    /**
     * Sugerencia de un elemento del lote.
     *
     * @param clave       la clave que envió el cliente
     * @param categoriaId categoría sugerida, o {@code null} si el origen es {@code NINGUNA}
     * @param origen      de dónde sale la sugerencia
     * @param confianza   entre 0 y 1 con dos decimales, o {@code null} si el origen es {@code NINGUNA}
     */
    record Resultado(String clave, UUID categoriaId, OrigenDeSugerencia origen, BigDecimal confianza) {
    }

    /** Convierte los resultados del dominio en su representación pública. */
    static SugerenciasLoteRespuesta de(List<SugerenciaDeElemento> sugerencias) {
        return new SugerenciasLoteRespuesta(sugerencias.stream()
                .map(elemento -> new Resultado(elemento.clave(), elemento.sugerencia().categoriaId(),
                        elemento.sugerencia().origen(), elemento.sugerencia().confianza()))
                .toList());
    }
}
