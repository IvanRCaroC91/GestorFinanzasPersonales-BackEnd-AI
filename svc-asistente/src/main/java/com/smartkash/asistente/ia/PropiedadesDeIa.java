package com.smartkash.asistente.ia;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * Configuración común de las funciones de IA del asistente, bajo {@code smartkash.ia}. Los valores
 * por defecto están en {@code application.yml}.
 *
 * <p>Regla: un valor ausente o incoherente impide arrancar, con el nombre de la propiedad en el
 * mensaje.</p>
 *
 * @param proveedor          qué proveedor de IA se usa
 * @param consentimiento     respuesta fija a la consulta de consentimiento
 * @param sugerenciasDiarias solicitudes al proveedor por usuario y día para clasificar; 0 desactiva la IA
 * @param tiempoMaximo       espera máxima por la respuesta del proveedor
 */
@ConfigurationProperties("smartkash.ia")
public record PropiedadesDeIa(Proveedor proveedor, Consentimiento consentimiento, int sugerenciasDiarias,
                              Duration tiempoMaximo) {

    /** Proveedores de IA disponibles. */
    public enum Proveedor {
        /** Proveedor determinista que no sale del servicio. */
        SIMULADO,
        /** Modelo local en Ollama; su dirección y su modelo están en {@code smartkash.ia.ollama}. */
        OLLAMA
    }

    /** Respuesta fija mientras el consentimiento no se consulte al servicio de identidad. */
    public enum Consentimiento {
        /** Nadie ha autorizado la IA: ningún dato sale hacia el proveedor. */
        DENEGADO,
        /** Todos han autorizado la IA. Solo para pruebas y demostraciones. */
        CONCEDIDO
    }

    public PropiedadesDeIa {
        if (proveedor == null) {
            throw new IllegalStateException("Falta smartkash.ia.proveedor");
        }
        if (consentimiento == null) {
            throw new IllegalStateException("Falta smartkash.ia.consentimiento");
        }
        if (sugerenciasDiarias < 0) {
            throw new IllegalStateException("smartkash.ia.sugerencias-diarias no puede ser negativa");
        }
        if (tiempoMaximo == null || tiempoMaximo.isNegative() || tiempoMaximo.isZero()) {
            throw new IllegalStateException("smartkash.ia.tiempo-maximo debe ser positivo");
        }
    }
}
