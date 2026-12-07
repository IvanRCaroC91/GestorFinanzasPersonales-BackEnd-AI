package com.smartkash.finanzas.sugerencias.puertos;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Puerto del contador diario de solicitudes que llegan al proveedor de IA.
 */
public interface CuotaDeIa {

    /**
     * Reserva solicitudes de la cuota del día en una sola operación atómica: con varias peticiones
     * simultáneas, la suma de lo concedido nunca supera el límite.
     *
     * @param usuarioId   propietario, tomado del token
     * @param dia         día de la cuota en la zona horaria contable
     * @param solicitadas cuántas solicitudes se quieren hacer (al menos una)
     * @param limite      máximo de solicitudes del usuario en el día
     * @return cuántas se concedieron, entre 0 y {@code solicitadas}
     */
    int reservar(UUID usuarioId, LocalDate dia, int solicitadas, int limite);
}
