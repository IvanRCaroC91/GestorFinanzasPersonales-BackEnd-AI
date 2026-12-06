package com.smartkash.finanzas.informes.adaptadores.web;

import com.smartkash.finanzas.informes.dominio.Distribucion;
import com.smartkash.finanzas.informes.dominio.GastoDeCategoria;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Representación del gasto del mes de una categoría en la distribución. {@code limite} y
 * {@code porcentajeUsado} van nulos si la categoría no tiene presupuesto ese mes.
 */
record ParteDeDistribucionRespuesta(UUID categoriaId, String nombre, String color, String icono, BigDecimal total,
                                    BigDecimal participacion, long numeroMovimientos, BigDecimal limite,
                                    BigDecimal porcentajeUsado) {

    /** Convierte una parte del reparto en su representación pública. */
    static ParteDeDistribucionRespuesta de(Distribucion.Parte parte) {
        GastoDeCategoria gasto = parte.gasto();
        return new ParteDeDistribucionRespuesta(gasto.categoriaId(), gasto.nombre(), gasto.color(), gasto.icono(),
                gasto.total(), parte.participacion(), gasto.numeroMovimientos(), gasto.limite(),
                gasto.porcentajeUsado());
    }
}
