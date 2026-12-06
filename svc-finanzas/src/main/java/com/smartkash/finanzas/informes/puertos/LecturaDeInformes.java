package com.smartkash.finanzas.informes.puertos;

import com.smartkash.finanzas.informes.dominio.EjecucionDelMes;
import com.smartkash.finanzas.informes.dominio.GastoDeCategoria;
import com.smartkash.finanzas.informes.dominio.LineaDeCategoria;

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
}
