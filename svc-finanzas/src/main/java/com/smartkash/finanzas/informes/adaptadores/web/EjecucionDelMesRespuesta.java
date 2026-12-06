package com.smartkash.finanzas.informes.adaptadores.web;

import com.smartkash.finanzas.informes.dominio.EjecucionDeCategoria;
import com.smartkash.finanzas.informes.dominio.EjecucionDelMes;
import com.smartkash.finanzas.informes.dominio.EstadoDePresupuesto;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;

/**
 * Representación de la ejecución de los presupuestos del mes en las respuestas de la API.
 */
record EjecucionDelMesRespuesta(YearMonth mes, BigDecimal totalPlanificado, BigDecimal totalEjecutadoPresupuestado,
                                BigDecimal gastoNoPresupuestado, List<PorCategoria> categorias) {

    /** Ejecución de una categoría con presupuesto. */
    record PorCategoria(UUID categoriaId, String nombre, BigDecimal limite, BigDecimal ejecutado,
                        BigDecimal disponible, BigDecimal porcentaje, EstadoDePresupuesto estado) {

        static PorCategoria de(EjecucionDeCategoria ejecucion) {
            return new PorCategoria(ejecucion.categoriaId(), ejecucion.nombre(), ejecucion.limite(),
                    ejecucion.ejecutado(), ejecucion.disponible(), ejecucion.porcentaje(), ejecucion.estado());
        }
    }

    /** Convierte la ejecución del dominio en su representación pública. */
    static EjecucionDelMesRespuesta de(EjecucionDelMes ejecucion) {
        return new EjecucionDelMesRespuesta(ejecucion.mes(), ejecucion.totalPlanificado(),
                ejecucion.totalEjecutadoPresupuestado(), ejecucion.gastoNoPresupuestado(),
                ejecucion.categorias().stream().map(PorCategoria::de).toList());
    }
}
