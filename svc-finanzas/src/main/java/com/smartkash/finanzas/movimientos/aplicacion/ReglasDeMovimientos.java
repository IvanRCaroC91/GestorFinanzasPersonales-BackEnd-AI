package com.smartkash.finanzas.movimientos.aplicacion;

import com.smartkash.finanzas.movimientos.dominio.LineaDeGasto;
import com.smartkash.finanzas.movimientos.dominio.Movimiento;
import com.smartkash.finanzas.movimientos.dominio.ReglaDeMovimientoIncumplida;
import com.smartkash.finanzas.movimientos.dominio.ReglaDeMovimientoIncumplida.Motivo;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Reglas que comparten el registro y la edición de movimientos: la fecha válida y la
 * construcción de las líneas de un gasto.
 */
final class ReglasDeMovimientos {

    private static final int ANIOS_HACIA_ATRAS = 10;

    private ReglasDeMovimientos() {
    }

    /**
     * Exige una fecha no posterior a hoy en Bogotá ni anterior a diez años.
     *
     * @throws ReglaDeMovimientoIncumplida si la fecha es futura o demasiado antigua
     */
    static void validarFecha(Clock reloj, LocalDate fecha) {
        Objects.requireNonNull(fecha, "La fecha es obligatoria");
        LocalDate hoy = LocalDate.now(reloj.withZone(Movimiento.ZONA_CONTABLE));
        if (fecha.isAfter(hoy)) {
            throw new ReglaDeMovimientoIncumplida(Motivo.FECHA_FUTURA);
        }
        if (fecha.isBefore(hoy.minusYears(ANIOS_HACIA_ATRAS))) {
            throw new ReglaDeMovimientoIncumplida(Motivo.FECHA_DEMASIADO_ANTIGUA);
        }
    }

    /**
     * Construye las líneas numeradas desde 1. La que no trae categoría recibe la del comercio y
     * la que no trae cantidad, 1.
     */
    static List<LineaDeGasto> lineas(List<NuevaLinea> nuevas, UUID categoriaDelComercio) {
        List<LineaDeGasto> lineas = new ArrayList<>();
        for (NuevaLinea linea : nuevas) {
            UUID categoria = linea.categoriaId() != null ? linea.categoriaId() : categoriaDelComercio;
            BigDecimal cantidad = linea.cantidad() != null ? linea.cantidad() : BigDecimal.ONE;
            lineas.add(new LineaDeGasto(UUID.randomUUID(), lineas.size() + 1, linea.descripcion(),
                    cantidad, linea.valorTotal(), categoria));
        }
        return lineas;
    }
}
