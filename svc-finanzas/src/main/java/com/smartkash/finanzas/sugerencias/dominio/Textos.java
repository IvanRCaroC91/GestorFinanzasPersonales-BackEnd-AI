package com.smartkash.finanzas.sugerencias.dominio;

import java.util.Objects;

/** Normalización común de los textos del área: sin espacios sobrantes y dentro de su largo máximo. */
final class Textos {

    private Textos() {
    }

    /**
     * Devuelve el texto sin espacios sobrantes.
     *
     * @throws IllegalArgumentException si queda vacío o supera {@code maximo} caracteres
     */
    static String obligatorio(String valor, int maximo, String campo) {
        Objects.requireNonNull(valor, campo + " es obligatorio");
        String limpio = valor.strip();
        if (limpio.isEmpty() || limpio.length() > maximo) {
            throw new IllegalArgumentException(campo + " debe tener entre 1 y " + maximo + " caracteres");
        }
        return limpio;
    }

    /**
     * Como {@link #obligatorio}, pero un valor nulo o en blanco se devuelve como {@code null}.
     *
     * @throws IllegalArgumentException si supera {@code maximo} caracteres
     */
    static String opcional(String valor, int maximo, String campo) {
        if (valor == null || valor.isBlank()) {
            return null;
        }
        return obligatorio(valor, maximo, campo);
    }
}
