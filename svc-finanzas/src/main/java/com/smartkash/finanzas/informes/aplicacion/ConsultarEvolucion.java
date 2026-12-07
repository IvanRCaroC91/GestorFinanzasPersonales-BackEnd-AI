package com.smartkash.finanzas.informes.aplicacion;

import com.smartkash.finanzas.informes.dominio.Evolucion;
import com.smartkash.finanzas.informes.puertos.LecturaDeInformes;

import java.time.YearMonth;
import java.util.Objects;
import java.util.UUID;

/**
 * Caso de uso: comparar el mes con los anteriores, con la serie de los doce meses que terminan
 * en él.
 */
public class ConsultarEvolucion {

    private final LecturaDeInformes lectura;

    public ConsultarEvolucion(LecturaDeInformes lectura) {
        this.lectura = Objects.requireNonNull(lectura, "La lectura es obligatoria");
    }

    /** Devuelve la evolución del usuario desde once meses antes de {@code mes} hasta {@code mes}. */
    public Evolucion consultar(UUID usuarioId, YearMonth mes) {
        Objects.requireNonNull(usuarioId, "El usuario es obligatorio");
        Objects.requireNonNull(mes, "El mes es obligatorio");
        return new Evolucion(lectura.evolucion(usuarioId, mes.minusMonths(Evolucion.MESES - 1L), mes));
    }
}
