package com.smartkash.finanzas.presupuestos.adaptadores.web;

import com.smartkash.finanzas.presupuestos.dominio.ResultadoCopia;

/** Representación del resultado de una copia de presupuestos en las respuestas de la API. */
record ResultadoCopiaRespuesta(int creados, int omitidos) {

    static ResultadoCopiaRespuesta de(ResultadoCopia resultado) {
        return new ResultadoCopiaRespuesta(resultado.creados(), resultado.omitidos());
    }
}
