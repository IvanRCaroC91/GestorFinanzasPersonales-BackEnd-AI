package com.smartkash.asistente.clasificacion.dominio;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Resultado de clasificar un movimiento con IA.
 *
 * <p>Con origen {@code NINGUNA} no hay categoría ni confianza; con origen {@code IA} hay ambas, y
 * la confianza está entre 0,00 y 1,00.</p>
 *
 * @param categoriaId categoría elegida, o {@code null} si el origen es {@code NINGUNA}
 * @param origen      origen del resultado ({@code IA} o {@code NINGUNA})
 * @param confianza   confianza entre 0,00 y 1,00, o {@code null} si el origen es {@code NINGUNA}
 * @param motivo      motivo interno
 */
public record ResultadoDeClasificacion(UUID categoriaId, OrigenDeClasificacion origen, BigDecimal confianza,
                                       MotivoDeClasificacion motivo) {

    public ResultadoDeClasificacion {
        Objects.requireNonNull(origen, "El origen es obligatorio");
        Objects.requireNonNull(motivo, "El motivo es obligatorio");
        boolean sinCategoria = origen == OrigenDeClasificacion.NINGUNA;
        if (sinCategoria != (categoriaId == null) || sinCategoria != (confianza == null)) {
            throw new IllegalArgumentException(
                    "Solo un resultado con origen NINGUNA puede carecer de categoría y de confianza");
        }
        if (motivo.conCategoria() == sinCategoria) {
            throw new IllegalArgumentException("El motivo " + motivo + " no corresponde al origen " + origen);
        }
        if (confianza != null) {
            if (!esConfianzaValida(confianza)) {
                throw new IllegalArgumentException("La confianza debe estar entre 0 y 1");
            }
            confianza = confianza.setScale(2, RoundingMode.HALF_UP);
        }
    }

    /** Resultado válido producido por el proveedor de IA. */
    public static ResultadoDeClasificacion porIa(UUID categoriaId, BigDecimal confianza) {
        return new ResultadoDeClasificacion(categoriaId, OrigenDeClasificacion.IA, confianza,
                MotivoDeClasificacion.RESPUESTA_DEL_PROVEEDOR);
    }

    /** Ausencia de clasificación, con su motivo interno. */
    public static ResultadoDeClasificacion ninguna(MotivoDeClasificacion motivo) {
        return new ResultadoDeClasificacion(null, OrigenDeClasificacion.NINGUNA, null, motivo);
    }

    /**
     * Valida la respuesta del proveedor contra las candidatas enviadas y el rango de confianza.
     *
     * @param respuesta  lo que devolvió el proveedor, o vacío si no encontró coincidencia
     * @param candidatas las mismas candidatas que se enviaron al proveedor
     * @return resultado válido con {@code IA} o {@code NINGUNA} si la respuesta se descarta
     */
    public static ResultadoDeClasificacion interpretar(Optional<RespuestaDelProveedor> respuesta,
                                                       List<CategoriaCandidata> candidatas) {
        if (respuesta.isEmpty()) {
            return ninguna(MotivoDeClasificacion.SIN_RESPUESTA_DEL_PROVEEDOR);
        }
        RespuestaDelProveedor valor = respuesta.get();
        boolean esCandidata = candidatas.stream().anyMatch(c -> c.id().equals(valor.categoriaId()));
        if (!esCandidata || !esConfianzaValida(valor.confianza())) {
            return ninguna(MotivoDeClasificacion.RESPUESTA_DESCARTADA);
        }
        return porIa(valor.categoriaId(), valor.confianza());
    }

    private static boolean esConfianzaValida(BigDecimal confianza) {
        return confianza.signum() >= 0 && confianza.compareTo(BigDecimal.ONE) <= 0;
    }
}
