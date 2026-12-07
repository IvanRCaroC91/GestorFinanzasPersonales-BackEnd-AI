package com.smartkash.finanzas.sugerencias.dominio;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Orden de clasificación de una sugerencia de categoría.
 *
 * <ol>
 *   <li>Regla del usuario: la categoría por defecto del comercio, si está entre las candidatas.
 *       Si se aplica, no se consulta la IA.</li>
 *   <li>Regla por NIT: prevista, pero todavía no hay de dónde aprenderla, así que se omite.</li>
 *   <li>IA, solo si el usuario dio su consentimiento y le queda cuota. Su respuesta solo vale si
 *       elige una de las candidatas con una confianza entre 0 y 1.</li>
 * </ol>
 *
 * <p>Si ningún paso da resultado, no hay sugerencia y el usuario elige a mano. Esta clase decide
 * los pasos 1 y 3; comprobar el consentimiento, reservar la cuota y llamar al proveedor lo hace el
 * caso de uso, en ese orden, a través de sus puertos.</p>
 */
public final class OrdenDeClasificacion {

    private OrdenDeClasificacion() {
    }

    /**
     * Intenta resolver la sugerencia sin la IA.
     *
     * @param categoriaDelComercio categoría por defecto del comercio del usuario, si lo tiene
     * @param candidatas           categorías del usuario del tipo del movimiento
     * @return la sugerencia por regla, una sugerencia vacía si no hay candidatas, o vacío si hace
     *         falta consultar la IA
     */
    public static Optional<Sugerencia> resolverSinIa(Optional<UUID> categoriaDelComercio,
                                                     List<CategoriaCandidata> candidatas) {
        Optional<UUID> regla = categoriaDelComercio.filter(id -> contiene(candidatas, id));
        if (regla.isPresent()) {
            return Optional.of(Sugerencia.porReglaDeUsuario(regla.get()));
        }
        if (candidatas.isEmpty()) {
            return Optional.of(Sugerencia.ninguna(MotivoDeSugerencia.SIN_CANDIDATAS));
        }
        return Optional.empty();
    }

    /**
     * Convierte la respuesta del proveedor en sugerencia. Descarta la que elige una categoría que no
     * está entre las candidatas (de otro usuario, de otro tipo o inventada) o cuya confianza no
     * está entre 0 y 1.
     *
     * @param respuesta  lo que respondió el proveedor, o vacío si no encontró nada
     * @param candidatas las mismas candidatas que se le enviaron
     * @return la sugerencia de IA o la ausencia de sugerencia, con su motivo
     */
    public static Sugerencia interpretar(Optional<RespuestaDelProveedor> respuesta,
                                         List<CategoriaCandidata> candidatas) {
        if (respuesta.isEmpty()) {
            return Sugerencia.ninguna(MotivoDeSugerencia.SIN_RESPUESTA_DEL_PROVEEDOR);
        }
        RespuestaDelProveedor valor = respuesta.get();
        if (!contiene(candidatas, valor.categoriaId()) || !Sugerencia.esConfianzaValida(valor.confianza())) {
            return Sugerencia.ninguna(MotivoDeSugerencia.RESPUESTA_DESCARTADA);
        }
        return Sugerencia.porIa(valor.categoriaId(), valor.confianza());
    }

    private static boolean contiene(List<CategoriaCandidata> candidatas, UUID categoriaId) {
        return candidatas.stream().anyMatch(c -> c.id().equals(categoriaId));
    }
}
