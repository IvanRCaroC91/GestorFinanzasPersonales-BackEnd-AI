package com.smartkash.finanzas.informes.aplicacion;

import com.smartkash.finanzas.informes.dominio.EjecucionDelMes;
import com.smartkash.finanzas.informes.puertos.LecturaDeInformes;

import java.time.YearMonth;
import java.util.Objects;
import java.util.UUID;

/**
 * Caso de uso: ver cómo va cada presupuesto del mes y cuánto se gastó fuera de ellos.
 */
public class ConsultarEjecucionDelMes {

    private final LecturaDeInformes lectura;

    public ConsultarEjecucionDelMes(LecturaDeInformes lectura) {
        this.lectura = Objects.requireNonNull(lectura, "La lectura es obligatoria");
    }

    /** Devuelve la ejecución de los presupuestos del usuario en el mes. */
    public EjecucionDelMes consultar(UUID usuarioId, YearMonth mes) {
        Objects.requireNonNull(usuarioId, "El usuario es obligatorio");
        Objects.requireNonNull(mes, "El mes es obligatorio");
        return lectura.ejecucionDelMes(usuarioId, mes);
    }
}
