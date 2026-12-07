package com.smartkash.finanzas.sugerencias.dominio;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;
import java.util.UUID;

/**
 * Categoría sugerida para un movimiento, con su origen y su confianza. Es solo una propuesta:
 * nunca se guarda ni se aplica sin que el usuario la acepte.
 *
 * <p>Reglas: con origen {@code NINGUNA} no hay categoría ni confianza; con cualquier otro origen
 * hay ambas, y la confianza va de 0 a 1 con dos decimales. El motivo debe concordar con el origen.</p>
 *
 * @param categoriaId categoría sugerida, o {@code null} si no hay sugerencia
 * @param origen      de dónde sale la sugerencia
 * @param confianza   entre 0,00 y 1,00, o {@code null} si no hay sugerencia
 * @param motivo      motivo interno, que no se expone en la API
 */
public record Sugerencia(UUID categoriaId, OrigenDeSugerencia origen, BigDecimal confianza,
                         MotivoDeSugerencia motivo) {

    /** Confianza de una regla del usuario: la eligió él mismo. */
    public static final BigDecimal CONFIANZA_DE_REGLA = new BigDecimal("1.00");

    public Sugerencia {
        Objects.requireNonNull(origen, "El origen es obligatorio");
        Objects.requireNonNull(motivo, "El motivo es obligatorio");
        boolean sinSugerencia = origen == OrigenDeSugerencia.NINGUNA;
        if (sinSugerencia != (categoriaId == null) || sinSugerencia != (confianza == null)) {
            throw new IllegalArgumentException(
                    "Solo una sugerencia con origen NINGUNA puede carecer de categoría y de confianza");
        }
        if (motivo.conCategoria() == sinSugerencia || !motivoConcuerda(origen, motivo)) {
            throw new IllegalArgumentException("El motivo " + motivo + " no corresponde al origen " + origen);
        }
        if (confianza != null) {
            if (!esConfianzaValida(confianza)) {
                throw new IllegalArgumentException("La confianza debe estar entre 0 y 1");
            }
            confianza = confianza.setScale(2, RoundingMode.HALF_UP);
        }
    }

    /** Sugerencia por la categoría por defecto del comercio, con confianza 1,00. */
    public static Sugerencia porReglaDeUsuario(UUID categoriaId) {
        return new Sugerencia(categoriaId, OrigenDeSugerencia.REGLA_USUARIO, CONFIANZA_DE_REGLA,
                MotivoDeSugerencia.REGLA_DE_COMERCIO);
    }

    /** Sugerencia del proveedor de IA ya validada contra las candidatas. */
    public static Sugerencia porIa(UUID categoriaId, BigDecimal confianza) {
        return new Sugerencia(categoriaId, OrigenDeSugerencia.IA, confianza, MotivoDeSugerencia.RESPUESTA_DEL_PROVEEDOR);
    }

    /**
     * Ausencia de sugerencia: el usuario elegirá la categoría a mano.
     *
     * @param motivo por qué no hay sugerencia; no puede ser un motivo con categoría
     */
    public static Sugerencia ninguna(MotivoDeSugerencia motivo) {
        return new Sugerencia(null, OrigenDeSugerencia.NINGUNA, null, motivo);
    }

    /** Indica si el valor está entre 0 y 1, ambos incluidos. */
    static boolean esConfianzaValida(BigDecimal confianza) {
        return confianza.signum() >= 0 && confianza.compareTo(BigDecimal.ONE) <= 0;
    }

    private static boolean motivoConcuerda(OrigenDeSugerencia origen, MotivoDeSugerencia motivo) {
        return switch (origen) {
            case REGLA_USUARIO -> motivo == MotivoDeSugerencia.REGLA_DE_COMERCIO;
            case IA -> motivo == MotivoDeSugerencia.RESPUESTA_DEL_PROVEEDOR;
            // La regla por NIT aún no existe; cuando exista tendrá su propio motivo.
            case REGLA_NIT -> false;
            case NINGUNA -> !motivo.conCategoria();
        };
    }
}
