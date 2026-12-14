package com.smartkash.asistente.resumenes.dominio;

import java.time.Instant;
import java.time.YearMonth;
import java.util.Objects;
import java.util.UUID;

/**
 * Resumen del mes en lenguaje sencillo. No se guarda: el identificador y la fecha se generan al
 * responder.
 *
 * @param id        identificador generado
 * @param mes       mes resumido
 * @param texto     texto del resumen (1 a 3000 caracteres)
 * @param origen    quién redactó el texto
 * @param hechos    cifras calculadas en las que se basa el texto
 * @param descargo  aviso de que es informativo
 * @param creadoEn  momento de generación
 */
public record Resumen(UUID id, YearMonth mes, String texto, OrigenDeResumen origen, HechosDelMes hechos,
                      String descargo, Instant creadoEn) {

    /** Largo máximo del texto según el contrato. */
    public static final int LARGO_MAXIMO_DEL_TEXTO = 3000;

    /** Aviso fijo que acompaña a todo resumen. */
    public static final String DESCARGO = "Este resumen es informativo y se basa solo en los movimientos que "
            + "registraste. No es asesoría financiera.";

    public Resumen {
        Objects.requireNonNull(id, "El identificador es obligatorio");
        Objects.requireNonNull(mes, "El mes es obligatorio");
        Objects.requireNonNull(origen, "El origen es obligatorio");
        Objects.requireNonNull(hechos, "Los hechos son obligatorios");
        Objects.requireNonNull(descargo, "El descargo es obligatorio");
        Objects.requireNonNull(creadoEn, "La fecha de creación es obligatoria");
        if (texto == null || texto.isBlank() || texto.length() > LARGO_MAXIMO_DEL_TEXTO) {
            throw new IllegalArgumentException("El texto debe tener entre 1 y " + LARGO_MAXIMO_DEL_TEXTO + " caracteres");
        }
    }
}
