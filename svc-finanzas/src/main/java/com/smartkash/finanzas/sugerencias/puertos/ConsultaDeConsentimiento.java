package com.smartkash.finanzas.sugerencias.puertos;

import java.util.UUID;

/**
 * Puerto para saber si el usuario autorizó el uso de IA con sus datos. El consentimiento lo
 * guarda el servicio de identidad.
 */
public interface ConsultaDeConsentimiento {

    /**
     * Indica si el usuario tiene vigente la autorización de uso de IA.
     *
     * @param usuarioId propietario, tomado del token
     * @return {@code true} solo si la autorización está concedida y no se ha revocado
     * @throws RuntimeException si no se puede consultar; el caso de uso lo trata como no concedido
     */
    boolean usoDeIaAutorizado(UUID usuarioId);
}
