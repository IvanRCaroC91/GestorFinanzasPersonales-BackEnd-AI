package com.smartkash.finanzas.metas.adaptadores.web;

/** La cabecera {@code Idempotency-Key} llegó vacía o con más caracteres de los admitidos. */
class ClaveDeIdempotenciaInvalida extends RuntimeException {

    ClaveDeIdempotenciaInvalida(String mensaje) {
        super(mensaje);
    }
}
