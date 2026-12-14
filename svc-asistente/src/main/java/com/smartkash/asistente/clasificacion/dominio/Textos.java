package com.smartkash.asistente.clasificacion.dominio;

import java.util.Objects;

/** Normalización común de los textos de clasificación: sin espacios sobrantes y con tope de largo. */
final class Textos {

    private Textos() {
    }

    static String obligatorio(String valor, int maximo, String campo) {
        Objects.requireNonNull(valor, campo + " es obligatorio");
        String limpio = valor.strip();
        if (limpio.isEmpty() || limpio.length() > maximo) {
            throw new IllegalArgumentException(campo + " debe tener entre 1 y " + maximo + " caracteres");
        }
        return limpio;
    }

    static String opcional(String valor, int maximo, String campo) {
        if (valor == null || valor.isBlank()) {
            return null;
        }
        return obligatorio(valor, maximo, campo);
    }
}
