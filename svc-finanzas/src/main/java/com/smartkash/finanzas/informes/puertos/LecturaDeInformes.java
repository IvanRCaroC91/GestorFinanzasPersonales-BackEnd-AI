package com.smartkash.finanzas.informes.puertos;

import com.smartkash.finanzas.informes.dominio.CifrasDelMes;
import com.smartkash.finanzas.informes.dominio.EjecucionDelMes;
import com.smartkash.finanzas.informes.dominio.GastoDeCategoria;
import com.smartkash.finanzas.informes.dominio.LineaDeCategoria;
import com.smartkash.finanzas.informes.dominio.MesDeEvolucion;

import java.time.YearMonth;
import java.util.List;
import java.util.UUID;

/**
 * Puerto de salida para leer los datos agregados de un mes. Solo cuentan los gastos efectivos
 * con fecha dentro del mes, y siempre a partir de sus líneas. Todas las lecturas se limitan al
 * propietario indicado.
 */
public interface LecturaDeInformes {

    /** Presupuestos del mes con su ejecutado y el gasto en categorías sin presupuesto. */
    EjecucionDelMes ejecucionDelMes(UUID usuarioId, YearMonth mes);

    /**
     * Gasto del mes por categoría de gasto.
     *
     * @param incluirVacias si es {@code true}, también las categorías de gasto sin gasto en el mes
     */
    List<GastoDeCategoria> gastoPorCategoria(UUID usuarioId, YearMonth mes, boolean incluirVacias);

    /** Líneas del mes de una categoría, del gasto más reciente al más antiguo. */
    List<LineaDeCategoria> lineasDeCategoria(UUID usuarioId, UUID categoriaId, YearMonth mes);

    /**
     * Ingresos, gastos y número de movimientos efectivos del mes, y saldo calculado de las
     * cuentas activas del usuario.
     */
    CifrasDelMes cifrasDelMes(UUID usuarioId, YearMonth mes);

    /**
     * Ingresos y gastos efectivos de cada mes entre {@code desde} y {@code hasta}, ambos incluidos
     * y en orden. Los meses sin movimientos también aparecen, en cero.
     */
    List<MesDeEvolucion> evolucion(UUID usuarioId, YearMonth desde, YearMonth hasta);
}
