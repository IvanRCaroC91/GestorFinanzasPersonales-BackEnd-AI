package com.smartkash.asistente.clasificacion.puertos;

import java.util.UUID;

/** Consulta si el usuario autorizó el envío de datos a un proveedor de IA. */
public interface ConsultaDeConsentimiento {

    /** Indica si el usuario dio su consentimiento para usar IA. */
    boolean usoDeIaAutorizado(UUID usuarioId);
}
