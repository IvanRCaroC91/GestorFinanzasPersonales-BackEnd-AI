package com.smartkash.finanzas.sugerencias.adaptadores.consentimiento;

import com.smartkash.finanzas.sugerencias.puertos.ConsultaDeConsentimiento;

import java.util.UUID;

/**
 * Consentimiento de IA fijado por configuración, igual para todos los usuarios. Sustituye a la
 * consulta al servicio de identidad mientras ese servicio no publique el consentimiento.
 *
 * <p>Por defecto está denegado, de modo que ningún dato sale hacia la IA. Concederlo a todos
 * solo es aceptable en pruebas y demostraciones.</p>
 */
public final class ConsentimientoPorConfiguracion implements ConsultaDeConsentimiento {

    private final boolean concedido;

    /**
     * Crea la consulta con una respuesta fija.
     *
     * @param concedido {@code true} para concederlo a todos los usuarios
     */
    public ConsentimientoPorConfiguracion(boolean concedido) {
        this.concedido = concedido;
    }

    @Override
    public boolean usoDeIaAutorizado(UUID usuarioId) {
        return concedido;
    }
}
