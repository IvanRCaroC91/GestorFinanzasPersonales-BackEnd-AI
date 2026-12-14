package com.smartkash.asistente.resumenes.adaptadores.configuracion;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * Configuración de la IA que redacta el resumen, bajo {@code smartkash.ia}. Los valores por
 * defecto están en {@code application.yml}.
 *
 * <p>Regla: un valor ausente o incoherente impide arrancar, con el nombre de la propiedad en el
 * mensaje.</p>
 *
 * @param proveedor      qué proveedor de IA se usa
 * @param consentimiento respuesta fija a la consulta de consentimiento
 * @param tiempoMaximo   espera máxima por la respuesta del proveedor
 */
@ConfigurationProperties("smartkash.ia")
record PropiedadesDeIa(Proveedor proveedor, Consentimiento consentimiento, Duration tiempoMaximo) {

    /** Proveedores de IA disponibles. */
    enum Proveedor {
        /** Proveedor determinista que no sale del servicio. */
        SIMULADO,
        /** Modelo local en Ollama; su dirección y su modelo están en {@code smartkash.ia.ollama}. */
        OLLAMA
    }

    /** Respuesta fija mientras el consentimiento no se consulte al servicio de identidad. */
    enum Consentimiento {
        /** Nadie ha autorizado la IA: ningún dato sale hacia el proveedor. */
        DENEGADO,
        /** Todos han autorizado la IA. Solo para pruebas y demostraciones. */
        CONCEDIDO
    }

    PropiedadesDeIa {
        if (proveedor == null) {
            throw new IllegalStateException("Falta smartkash.ia.proveedor");
        }
        if (consentimiento == null) {
            throw new IllegalStateException("Falta smartkash.ia.consentimiento");
        }
        if (tiempoMaximo == null || tiempoMaximo.isNegative() || tiempoMaximo.isZero()) {
            throw new IllegalStateException("smartkash.ia.tiempo-maximo debe ser positivo");
        }
    }
}
