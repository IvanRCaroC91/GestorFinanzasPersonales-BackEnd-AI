package com.smartkash.finanzas.informes.aplicacion;

import com.smartkash.finanzas.informes.dominio.ResumenDelMes;
import com.smartkash.finanzas.informes.puertos.LecturaDeInformes;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.Objects;
import java.util.UUID;

/**
 * Caso de uso: ver la situación del mes de un vistazo.
 *
 * <p>Valores provisionales mientras no existan sus fuentes: los recurrentes pendientes son 0
 * porque aún no hay movimientos recurrentes, y las cuotas de deuda se desconocen porque este
 * servicio todavía no consulta el de deudas. Con cuotas desconocidas, el resumen indica que no
 * hay datos de deudas y no calcula el disponible tras compromisos.</p>
 */
public class ConsultarResumenDelMes {

    /** Aún no hay movimientos recurrentes: nada queda pendiente de confirmar. */
    private static final BigDecimal SIN_RECURRENTES = BigDecimal.ZERO;

    private final LecturaDeInformes lectura;

    public ConsultarResumenDelMes(LecturaDeInformes lectura) {
        this.lectura = Objects.requireNonNull(lectura, "La lectura es obligatoria");
    }

    /** Devuelve los indicadores del usuario en el mes. */
    public ResumenDelMes consultar(UUID usuarioId, YearMonth mes) {
        Objects.requireNonNull(usuarioId, "El usuario es obligatorio");
        Objects.requireNonNull(mes, "El mes es obligatorio");
        return new ResumenDelMes(lectura.cifrasDelMes(usuarioId, mes), SIN_RECURRENTES, null);
    }
}
