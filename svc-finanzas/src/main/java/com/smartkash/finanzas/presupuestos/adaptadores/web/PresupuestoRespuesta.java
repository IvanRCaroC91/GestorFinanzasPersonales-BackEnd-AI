package com.smartkash.finanzas.presupuestos.adaptadores.web;

import com.smartkash.finanzas.presupuestos.dominio.Presupuesto;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.UUID;

/**
 * Representación de un presupuesto en las respuestas de la API.
 */
record PresupuestoRespuesta(UUID id, UUID categoriaId, YearMonth mes, BigDecimal limite, long version) {

    /** Convierte un presupuesto del dominio en su representación pública. */
    static PresupuestoRespuesta de(Presupuesto presupuesto) {
        return new PresupuestoRespuesta(presupuesto.id(), presupuesto.categoriaId(), presupuesto.mes(),
                presupuesto.limite(), presupuesto.version());
    }
}
