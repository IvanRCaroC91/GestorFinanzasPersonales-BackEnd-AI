package com.smartkash.finanzas.sugerencias.adaptadores.web;

import com.smartkash.finanzas.sugerencias.dominio.ConsultaDeSugerencia;
import com.smartkash.finanzas.sugerencias.dominio.TipoDeMovimiento;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/**
 * Parámetros de la consulta de una sugerencia, leídos de la URL. Todos llegan como texto y se
 * validan aquí, para que un valor mal formado responda 400 con el nombre del campo.
 *
 * @param descripcion texto del movimiento (1 a 140 caracteres)
 * @param comercio    nombre del comercio, opcional (1 a 100 caracteres)
 * @param importe     importe positivo con hasta 12 dígitos enteros y 2 decimales, por ejemplo {@code 25000.00}
 * @param tipo        {@code INGRESO} o {@code GASTO}
 */
record ParametrosDeSugerencia(
        @NotBlank(message = "La descripción es obligatoria")
        @Size(max = LARGO_MAXIMO_DE_LA_DESCRIPCION,
                message = "La descripción admite como máximo " + LARGO_MAXIMO_DE_LA_DESCRIPCION + " caracteres")
        String descripcion,

        @Size(min = 1, max = ConsultaDeSugerencia.LARGO_MAXIMO_DEL_COMERCIO,
                message = "El comercio debe tener entre 1 y " + ConsultaDeSugerencia.LARGO_MAXIMO_DEL_COMERCIO
                        + " caracteres")
        String comercio,

        @NotNull(message = "El importe es obligatorio")
        @Pattern(regexp = PATRON_DEL_IMPORTE, message = MENSAJE_DEL_IMPORTE)
        String importe,

        @NotNull(message = "El tipo es obligatorio")
        @Pattern(regexp = "INGRESO|GASTO", message = "El tipo debe ser INGRESO o GASTO")
        String tipo) {

    /** El contrato limita la descripción de esta consulta a 140 caracteres; el lote admite 500. */
    static final int LARGO_MAXIMO_DE_LA_DESCRIPCION = 140;

    /** Hasta 12 dígitos enteros y 2 decimales, con al menos un dígito distinto de cero. */
    static final String PATRON_DEL_IMPORTE = "(?=.*[1-9])\\d{1,12}(\\.\\d{1,2})?";

    static final String MENSAJE_DEL_IMPORTE =
            "El importe debe ser mayor que cero, con hasta 12 dígitos enteros y 2 decimales";

    /** Convierte los parámetros ya validados en la consulta del dominio. */
    ConsultaDeSugerencia comoConsulta() {
        return new ConsultaDeSugerencia(descripcion, comercio, null, new BigDecimal(importe),
                TipoDeMovimiento.valueOf(tipo));
    }
}
