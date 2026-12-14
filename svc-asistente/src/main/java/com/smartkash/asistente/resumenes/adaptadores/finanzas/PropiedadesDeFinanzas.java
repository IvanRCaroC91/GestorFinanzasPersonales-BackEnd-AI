package com.smartkash.asistente.resumenes.adaptadores.finanzas;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * Configuración de las llamadas al servicio de finanzas, leída de {@code asistente.finanzas}. Si
 * falta algún valor, el servicio no arranca.
 *
 * @param url            dirección base del servicio de finanzas
 * @param tiempoConexion espera máxima para conectar
 * @param tiempoLectura  espera máxima por cada respuesta
 */
@ConfigurationProperties("asistente.finanzas")
record PropiedadesDeFinanzas(String url, Duration tiempoConexion, Duration tiempoLectura) {

    /**
     * Comprueba que haya dirección y tiempos máximos positivos.
     *
     * @throws IllegalStateException si falta alguno o no es válido
     */
    PropiedadesDeFinanzas {
        if (url == null || url.isBlank()) {
            throw new IllegalStateException("Falta asistente.finanzas.url (variable ASISTENTE_FINANZAS_URL)");
        }
        exigirPositivo(tiempoConexion, "asistente.finanzas.tiempo-conexion");
        exigirPositivo(tiempoLectura, "asistente.finanzas.tiempo-lectura");
    }

    private static void exigirPositivo(Duration tiempo, String propiedad) {
        if (tiempo == null || tiempo.isNegative() || tiempo.isZero()) {
            throw new IllegalStateException(propiedad + " debe ser positivo");
        }
    }
}
