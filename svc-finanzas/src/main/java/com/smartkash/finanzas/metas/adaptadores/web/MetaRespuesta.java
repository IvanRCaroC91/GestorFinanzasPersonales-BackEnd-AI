package com.smartkash.finanzas.metas.adaptadores.web;

import com.smartkash.finanzas.metas.dominio.EstadoDeMeta;
import com.smartkash.finanzas.metas.dominio.SituacionDeMeta;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/** Representación de una meta en las respuestas de la API, con los campos del contrato. */
record MetaRespuesta(UUID id, String nombre, BigDecimal objetivo, LocalDate fechaObjetivo, BigDecimal aportado,
                     BigDecimal progreso, BigDecimal aporteMensualRequerido, EstadoDeMeta estado) {

    /** Convierte la situación de la meta en su representación pública. */
    static MetaRespuesta de(SituacionDeMeta meta) {
        return new MetaRespuesta(meta.id(), meta.nombre(), meta.objetivo(), meta.fechaObjetivo(), meta.aportado(),
                meta.progreso(), meta.aporteMensualRequerido(), meta.estado());
    }
}
