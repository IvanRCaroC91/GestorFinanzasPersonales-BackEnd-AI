package com.smartkash.finanzas.metas.puertos;

import com.smartkash.finanzas.metas.dominio.SituacionDeMeta;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Claves de idempotencia ya usadas en aportes a metas, con la huella del contenido y la
 * respuesta que se dio, para responder lo mismo a un reintento.
 */
public interface RegistroDeIdempotencia {

    /**
     * Respuesta guardada para una clave.
     *
     * @param huella resumen del contenido de la primera solicitud
     */
    record RespuestaGuardada(String huella, SituacionDeMeta respuesta) {

        public RespuestaGuardada {
            Objects.requireNonNull(huella, "La huella es obligatoria");
            Objects.requireNonNull(respuesta, "La respuesta es obligatoria");
        }
    }

    /** Busca la clave dentro de la operación protegida ({@code ambito}). */
    Optional<RespuestaGuardada> buscar(String ambito, String clave);

    /** Guarda la clave con la huella de la solicitud y la respuesta dada. */
    void guardar(String ambito, String clave, UUID usuarioId, String huella, SituacionDeMeta respuesta);
}
