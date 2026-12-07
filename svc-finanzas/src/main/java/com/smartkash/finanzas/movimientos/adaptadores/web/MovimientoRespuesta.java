package com.smartkash.finanzas.movimientos.adaptadores.web;

import com.smartkash.finanzas.movimientos.dominio.EstadoDeMovimiento;
import com.smartkash.finanzas.movimientos.dominio.LineaDeGasto;
import com.smartkash.finanzas.movimientos.dominio.Movimiento;
import com.smartkash.finanzas.movimientos.dominio.OrigenDeMovimiento;
import com.smartkash.finanzas.movimientos.dominio.TipoDeMovimiento;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Representación de un movimiento en las respuestas de la API. En el ingreso, el comercio va
 * nulo y las líneas vacías; en el gasto, la categoría va nula porque está en cada línea. El
 * motivo de anulación solo tiene valor en los anulados.
 */
record MovimientoRespuesta(UUID id, TipoDeMovimiento tipo, BigDecimal importe, LocalDate fecha,
                           UUID categoriaId, String descripcion, UUID comercioId, String comercio,
                           List<Linea> lineas, String notas, EstadoDeMovimiento estado,
                           String motivoAnulacion, OrigenDeMovimiento origen, Instant creadoEn,
                           long version) {

    /** Producto de un gasto en la respuesta. */
    record Linea(UUID id, int numero, String descripcion, BigDecimal cantidad, BigDecimal valorTotal,
                 UUID categoriaId) {

        static Linea de(LineaDeGasto linea) {
            return new Linea(linea.id(), linea.numero(), linea.descripcion(), linea.cantidad(),
                    linea.valorTotal(), linea.categoriaId());
        }
    }

    /** Convierte un movimiento del dominio en su representación pública. */
    static MovimientoRespuesta de(Movimiento movimiento) {
        return new MovimientoRespuesta(movimiento.id(), movimiento.tipo(), movimiento.importe(), movimiento.fecha(),
                movimiento.categoriaId(), movimiento.descripcion(), movimiento.comercioId(), movimiento.comercio(),
                movimiento.lineas().stream().map(Linea::de).toList(), movimiento.notas(), movimiento.estado(),
                movimiento.motivoAnulacion(), movimiento.origen(), movimiento.creadoEn(), movimiento.version());
    }
}
