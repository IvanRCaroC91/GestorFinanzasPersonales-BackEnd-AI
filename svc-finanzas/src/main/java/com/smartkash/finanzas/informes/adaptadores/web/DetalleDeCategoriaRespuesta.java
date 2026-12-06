package com.smartkash.finanzas.informes.adaptadores.web;

import com.smartkash.finanzas.informes.dominio.DetalleDeCategoria;
import com.smartkash.finanzas.informes.dominio.LineaDeCategoria;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;

/**
 * Representación de los productos del mes de una categoría en las respuestas de la API.
 */
record DetalleDeCategoriaRespuesta(UUID categoriaId, YearMonth mes, BigDecimal total, List<Linea> lineas) {

    /** Producto con el gasto y el comercio al que pertenece. */
    record Linea(UUID movimientoId, LocalDate fecha, String comercio, String descripcion, BigDecimal cantidad,
                 BigDecimal valorTotal) {

        static Linea de(LineaDeCategoria linea) {
            return new Linea(linea.movimientoId(), linea.fecha(), linea.comercio(), linea.descripcion(),
                    linea.cantidad(), linea.valorTotal());
        }
    }

    /** Convierte el detalle del dominio en su representación pública. */
    static DetalleDeCategoriaRespuesta de(DetalleDeCategoria detalle) {
        return new DetalleDeCategoriaRespuesta(detalle.categoriaId(), detalle.mes(), detalle.total(),
                detalle.lineas().stream().map(Linea::de).toList());
    }
}
