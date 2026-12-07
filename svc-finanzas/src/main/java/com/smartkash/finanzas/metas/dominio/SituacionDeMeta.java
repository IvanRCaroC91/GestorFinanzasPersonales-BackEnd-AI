package com.smartkash.finanzas.metas.dominio;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Fotografía de una meta en un día concreto, con los valores calculados a esa fecha. Es lo que
 * se muestra a la persona y lo que se guarda para responder igual a un reintento.
 */
public record SituacionDeMeta(UUID id, String nombre, BigDecimal objetivo, LocalDate fechaObjetivo,
                              BigDecimal aportado, BigDecimal progreso, BigDecimal aporteMensualRequerido,
                              EstadoDeMeta estado) {

    /** Calcula la situación de la meta en el día {@code hoy}. */
    public static SituacionDeMeta de(Meta meta, LocalDate hoy) {
        return new SituacionDeMeta(meta.id(), meta.nombre(), meta.objetivo(), meta.fechaObjetivo(), meta.aportado(),
                meta.progreso(), meta.aporteMensualRequerido(hoy), meta.estado(hoy));
    }
}
