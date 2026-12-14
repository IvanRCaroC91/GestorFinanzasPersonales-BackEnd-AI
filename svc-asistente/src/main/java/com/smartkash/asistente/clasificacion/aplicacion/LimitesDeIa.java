package com.smartkash.asistente.clasificacion.aplicacion;

import java.time.Duration;
import java.util.Objects;

/**
 * Límites operativos para la clasificación con IA.
 *
 * @param sugerenciasDiarias solicitudes al proveedor por usuario y día (0 desactiva la IA)
 * @param tiempoMaximo       espera máxima por la respuesta del proveedor; positiva
 */
public record LimitesDeIa(int sugerenciasDiarias, Duration tiempoMaximo) {

    public LimitesDeIa {
        Objects.requireNonNull(tiempoMaximo, "El tiempo máximo es obligatorio");
        if (sugerenciasDiarias < 0) {
            throw new IllegalArgumentException("La cuota diaria no puede ser negativa");
        }
        if (tiempoMaximo.isNegative() || tiempoMaximo.isZero()) {
            throw new IllegalArgumentException("El tiempo máximo debe ser positivo");
        }
    }
}
