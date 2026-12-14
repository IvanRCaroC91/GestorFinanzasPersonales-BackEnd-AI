package com.smartkash.asistente.clasificacion.dominio;

/** Origen de una clasificación de movimiento realizada por el asistente. */
public enum OrigenDeClasificacion {

    /** Elegida por un proveedor de IA dentro de las candidatas recibidas. */
    IA,
    /** Sin sugerencia: sin candidatas, sin consentimiento, sin cuota o sin respuesta válida. */
    NINGUNA
}
