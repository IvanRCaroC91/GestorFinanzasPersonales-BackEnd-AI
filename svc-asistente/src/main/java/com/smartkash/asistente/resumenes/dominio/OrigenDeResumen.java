package com.smartkash.asistente.resumenes.dominio;

/** Quién redactó el texto del resumen. */
public enum OrigenDeResumen {
    /** El redactor de IA, con todas sus cifras comprobadas contra los hechos. */
    IA,
    /** La plantilla fija, usada cuando el texto de la IA no se pudo obtener o no pasó la comprobación. */
    PLANTILLA
}
