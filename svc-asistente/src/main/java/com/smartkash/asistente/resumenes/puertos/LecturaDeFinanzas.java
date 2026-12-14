package com.smartkash.asistente.resumenes.puertos;

import com.smartkash.asistente.resumenes.dominio.GastoDeCategoria;
import com.smartkash.asistente.resumenes.dominio.MesDeEvolucion;

import java.time.YearMonth;
import java.util.List;

/** Puerto para leer los agregados del usuario autenticado, que guarda el servicio de finanzas. */
public interface LecturaDeFinanzas {

    /**
     * Ingresos y gastos de los últimos meses, incluido el indicado.
     *
     * @param hasta    último mes de la serie
     * @param cantidad número de meses, entre 1 y 12
     * @return los meses, consecutivos y del más antiguo al más reciente
     * @throws FinanzasNoDisponible si no se pueden obtener
     */
    List<MesDeEvolucion> ultimosMeses(YearMonth hasta, int cantidad);

    /**
     * Gasto de un mes por categoría.
     *
     * @param mes mes consultado
     * @return las categorías con gasto; vacía si no hubo
     * @throws FinanzasNoDisponible si no se puede obtener
     */
    List<GastoDeCategoria> gastoPorCategoria(YearMonth mes);
}
