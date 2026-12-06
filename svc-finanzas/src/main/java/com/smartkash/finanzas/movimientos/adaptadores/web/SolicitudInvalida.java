package com.smartkash.finanzas.movimientos.adaptadores.web;

import com.smartkash.nucleo.web.errores.ErrorCampo;

import java.util.Comparator;
import java.util.List;

/**
 * Indica que cada campo tiene buena forma pero la solicitud, en conjunto, no es válida: por
 * ejemplo, un ingreso con líneas o una página negativa. Se responde como error de validación.
 */
class SolicitudInvalida extends RuntimeException {

    private final List<ErrorCampo> errores;

    /** Los errores se ordenan para que la misma solicitud reciba siempre la misma respuesta. */
    SolicitudInvalida(List<ErrorCampo> errores) {
        super("Revisa los campos indicados.");
        this.errores = errores.stream()
                .sorted(Comparator.comparing(ErrorCampo::campo).thenComparing(ErrorCampo::mensaje))
                .toList();
    }

    /** Lanza la excepción si hay algún error; si la lista está vacía, no hace nada. */
    static void siHay(List<ErrorCampo> errores) {
        if (!errores.isEmpty()) {
            throw new SolicitudInvalida(errores);
        }
    }

    List<ErrorCampo> errores() {
        return errores;
    }
}
