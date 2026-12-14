package com.smartkash.asistente.seguridad;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuración necesaria para validar los tokens de acceso, leída de {@code asistente.seguridad}.
 *
 * <p>Si falta algún valor, el servicio no arranca: no debe funcionar con una validación
 * incompleta.</p>
 *
 * @param jwksUri dirección donde el servicio de identidad publica sus claves públicas
 * @param emisor  valor exigido en el dato {@code iss}; igual al que configura identidad
 */
@ConfigurationProperties("asistente.seguridad")
record PropiedadesDeSeguridad(String jwksUri, String emisor) {

    /**
     * Comprueba que los dos datos estén presentes.
     *
     * @throws IllegalStateException si falta alguno o está en blanco
     */
    PropiedadesDeSeguridad {
        if (jwksUri == null || jwksUri.isBlank()) {
            throw new IllegalStateException("Falta asistente.seguridad.jwks-uri (variable ASISTENTE_JWKS_URI)");
        }
        if (emisor == null || emisor.isBlank()) {
            throw new IllegalStateException("Falta asistente.seguridad.emisor (variable ASISTENTE_TOKEN_EMISOR)");
        }
    }
}
