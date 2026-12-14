package com.smartkash.asistente.resumenes.dominio;

import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Comprueba que un texto solo menciona cifras de los hechos. Así una IA que inventa o deforma un
 * número queda descartada.
 */
public final class VerificadorDeCifras {

    /** Un número con separadores de miles o decimales: {@code 2026}, {@code 1.250.000}, {@code 34,5}. */
    private static final Pattern NUMERO = Pattern.compile("\\d+(?:[.,]\\d+)*");

    private VerificadorDeCifras() {
    }

    /**
     * Indica si todos los números del texto están entre las cifras permitidas de los hechos.
     *
     * @param texto  texto a comprobar
     * @param hechos hechos del mes
     * @return {@code true} si no hay ningún número ajeno a los hechos
     */
    public static boolean soloCifrasDe(String texto, HechosDelMes hechos) {
        Set<String> permitidas = hechos.cifrasPermitidas();
        Matcher numeros = NUMERO.matcher(texto);
        while (numeros.find()) {
            if (!permitidas.contains(numeros.group())) {
                return false;
            }
        }
        return true;
    }
}
