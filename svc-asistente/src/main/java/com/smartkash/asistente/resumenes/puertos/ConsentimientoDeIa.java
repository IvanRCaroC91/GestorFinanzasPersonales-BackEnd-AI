package com.smartkash.asistente.resumenes.puertos;

import java.util.UUID;

/** Puerto para saber si el usuario autorizó el uso de IA con sus datos. */
public interface ConsentimientoDeIa {

    /**
     * Indica si el usuario tiene vigente la autorización de uso de IA.
     *
     * @param usuarioId propietario, tomado del token
     * @return {@code true} solo si está concedida
     */
    boolean usoDeIaAutorizado(UUID usuarioId);
}
