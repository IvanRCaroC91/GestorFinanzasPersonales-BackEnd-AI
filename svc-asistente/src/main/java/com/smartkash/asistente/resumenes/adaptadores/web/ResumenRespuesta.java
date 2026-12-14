package com.smartkash.asistente.resumenes.adaptadores.web;

import com.smartkash.asistente.resumenes.dominio.HechosDelMes;
import com.smartkash.asistente.resumenes.dominio.OrigenDeResumen;
import com.smartkash.asistente.resumenes.dominio.Resumen;

import java.time.Instant;
import java.time.YearMonth;
import java.util.UUID;

/** Resumen del mes en las respuestas de la API, con los campos del contrato. */
record ResumenRespuesta(UUID id, YearMonth mes, String texto, OrigenDeResumen origen, HechosDelMes hechos,
                        String descargo, Instant creadoEn) {

    /** Convierte el resumen del dominio en su representación pública. */
    static ResumenRespuesta de(Resumen resumen) {
        return new ResumenRespuesta(resumen.id(), resumen.mes(), resumen.texto(), resumen.origen(),
                resumen.hechos(), resumen.descargo(), resumen.creadoEn());
    }
}
