package com.smartkash.finanzas.movimientos.puertos;

import com.smartkash.finanzas.movimientos.dominio.Movimiento;

import java.util.List;

/**
 * Una página de resultados de búsqueda, ordenada del más reciente al más antiguo.
 *
 * @param pagina         número de página, desde 0
 * @param tamano         tamaño de página pedido
 * @param totalElementos cantidad de movimientos que cumplen el filtro
 */
public record PaginaDeMovimientos(List<Movimiento> contenido, int pagina, int tamano, long totalElementos) {

    public PaginaDeMovimientos {
        contenido = List.copyOf(contenido);
    }

    /** Cantidad de páginas necesarias para mostrar todos los resultados. */
    public int totalPaginas() {
        return (int) ((totalElementos + tamano - 1) / tamano);
    }
}
