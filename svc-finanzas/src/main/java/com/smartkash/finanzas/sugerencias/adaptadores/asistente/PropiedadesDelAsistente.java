package com.smartkash.finanzas.sugerencias.adaptadores.asistente;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * Configuración de las llamadas HTTP al servicio de asistente bajo {@code finanzas.asistente}. Si
 * falta algún valor o no es positivo, el servicio no arranca.
 *
 * @param url            dirección base del servicio de asistente
 * @param tiempoConexion espera máxima para abrir conexión
 * @param tiempoLectura  espera máxima por respuesta (debe superar el tiempo máximo del asistente)
 */
@ConfigurationProperties("finanzas.asistente")
record PropiedadesDelAsistente(String url, Duration tiempoConexion, Duration tiempoLectura) {

    PropiedadesDelAsistente {
        if (url == null || url.isBlank()) {
            throw new IllegalStateException("Falta finanzas.asistente.url (variable FINANZAS_ASISTENTE_URL)");
        }
        exigirPositivo(tiempoConexion, "finanzas.asistente.tiempo-conexion");
        exigirPositivo(tiempoLectura, "finanzas.asistente.tiempo-lectura");
    }

    private static void exigirPositivo(Duration tiempo, String propiedad) {
        if (tiempo == null || tiempo.isNegative() || tiempo.isZero()) {
            throw new IllegalStateException(propiedad + " debe ser positivo");
        }
    }
}
