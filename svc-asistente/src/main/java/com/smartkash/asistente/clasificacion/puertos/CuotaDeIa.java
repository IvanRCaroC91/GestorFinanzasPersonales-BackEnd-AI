package com.smartkash.asistente.clasificacion.puertos;

import java.time.LocalDate;
import java.util.UUID;

/** Contador diario de solicitudes de IA por usuario, fecha y función. */
public interface CuotaDeIa {

    /**
     * Reserva de forma atómica hasta {@code solicitadas} unidades de la cuota diaria.
     *
     * @param usuarioId   propietario, tomado del token
     * @param fecha       día de la cuota (en {@code America/Bogota})
     * @param funcion     función de IA que solicita cuota (por ejemplo {@code SUGERENCIA})
     * @param solicitadas solicitudes deseadas; al menos 1
     * @param limite      tope diario; 0 no concede ninguna
     * @return cuántas solicitudes se concedieron (entre 0 y {@code solicitadas})
     */
    int reservar(UUID usuarioId, LocalDate fecha, String funcion, int solicitadas, int limite);
}
