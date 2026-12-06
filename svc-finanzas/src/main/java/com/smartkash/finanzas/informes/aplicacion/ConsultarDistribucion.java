package com.smartkash.finanzas.informes.aplicacion;

import com.smartkash.finanzas.informes.dominio.Distribucion;
import com.smartkash.finanzas.informes.puertos.LecturaDeInformes;

import java.time.YearMonth;
import java.util.Objects;
import java.util.UUID;

/**
 * Caso de uso: ver en qué categorías se fue el dinero del mes.
 */
public class ConsultarDistribucion {

    private final LecturaDeInformes lectura;

    public ConsultarDistribucion(LecturaDeInformes lectura) {
        this.lectura = Objects.requireNonNull(lectura, "La lectura es obligatoria");
    }

    /**
     * @param incluirVacias si es {@code true}, también las categorías de gasto sin gasto en el mes
     * @return el reparto ordenado de mayor a menor gasto, con participaciones que suman 100
     */
    public Distribucion consultar(UUID usuarioId, YearMonth mes, boolean incluirVacias) {
        Objects.requireNonNull(usuarioId, "El usuario es obligatorio");
        Objects.requireNonNull(mes, "El mes es obligatorio");
        return Distribucion.de(lectura.gastoPorCategoria(usuarioId, mes, incluirVacias));
    }
}
