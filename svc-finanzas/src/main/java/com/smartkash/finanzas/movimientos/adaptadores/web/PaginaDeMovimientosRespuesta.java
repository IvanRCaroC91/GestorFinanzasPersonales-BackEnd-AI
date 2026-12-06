package com.smartkash.finanzas.movimientos.adaptadores.web;

import com.smartkash.finanzas.movimientos.puertos.PaginaDeMovimientos;

import java.util.List;

/**
 * Representación de una página del historial en las respuestas de la API.
 *
 * @param pagina número de la página, desde 0
 */
record PaginaDeMovimientosRespuesta(List<MovimientoRespuesta> contenido, int pagina, int tamano,
                                    long totalElementos, int totalPaginas) {

    /** Convierte una página del puerto en su representación pública. */
    static PaginaDeMovimientosRespuesta de(PaginaDeMovimientos pagina) {
        return new PaginaDeMovimientosRespuesta(
                pagina.contenido().stream().map(MovimientoRespuesta::de).toList(),
                pagina.pagina(), pagina.tamano(), pagina.totalElementos(), pagina.totalPaginas());
    }
}
