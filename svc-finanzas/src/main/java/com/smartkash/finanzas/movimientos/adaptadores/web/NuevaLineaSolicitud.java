package com.smartkash.finanzas.movimientos.adaptadores.web;

import com.smartkash.finanzas.movimientos.aplicacion.NuevaLinea;
import com.smartkash.finanzas.movimientos.dominio.LineaDeGasto;
import com.smartkash.finanzas.movimientos.dominio.Movimiento;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Producto de un gasto nuevo dentro de la solicitud.
 *
 * @param cantidad    opcional; por defecto 1
 * @param categoriaId opcional; por defecto la categoría del comercio
 */
record NuevaLineaSolicitud(
        @NotBlank(message = "La descripción de la línea es obligatoria")
        @Size(max = LineaDeGasto.LARGO_MAXIMO_DE_LA_DESCRIPCION,
                message = "La descripción de la línea admite como máximo "
                        + LineaDeGasto.LARGO_MAXIMO_DE_LA_DESCRIPCION + " caracteres")
        String descripcion,

        @Positive(message = "La cantidad debe ser mayor que cero")
        @Digits(integer = LineaDeGasto.DIGITOS_ENTEROS_DE_LA_CANTIDAD, fraction = LineaDeGasto.DECIMALES_DE_LA_CANTIDAD,
                message = "La cantidad admite como máximo " + LineaDeGasto.DIGITOS_ENTEROS_DE_LA_CANTIDAD
                        + " dígitos enteros y " + LineaDeGasto.DECIMALES_DE_LA_CANTIDAD + " decimales")
        BigDecimal cantidad,

        @NotNull(message = "El valor de la línea es obligatorio")
        @Positive(message = "El valor de la línea debe ser mayor que cero")
        @Digits(integer = Movimiento.DIGITOS_ENTEROS_DEL_IMPORTE, fraction = Movimiento.DECIMALES_DEL_IMPORTE,
                message = "El valor de la línea admite como máximo " + Movimiento.DIGITOS_ENTEROS_DEL_IMPORTE
                        + " dígitos enteros y " + Movimiento.DECIMALES_DEL_IMPORTE + " decimales")
        BigDecimal valorTotal,

        UUID categoriaId) {

    /** Convierte la línea en el dato de entrada del caso de uso. */
    NuevaLinea comoNuevaLinea() {
        return new NuevaLinea(descripcion, cantidad, valorTotal, categoriaId);
    }
}
