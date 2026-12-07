package com.smartkash.finanzas.sugerencias.adaptadores.web;

import com.smartkash.finanzas.sugerencias.dominio.ConsultaDeSugerencia;
import com.smartkash.finanzas.sugerencias.dominio.ElementoAClasificar;
import com.smartkash.finanzas.sugerencias.dominio.TipoDeMovimiento;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/**
 * Elemento de un lote de sugerencias, por ejemplo una línea de factura.
 *
 * @param clave       identificador que elige el cliente para reconocer el resultado (1 a 40 caracteres)
 * @param descripcion texto de la línea (1 a 500 caracteres)
 * @param comercio    nombre del comercio, opcional (1 a 100 caracteres)
 * @param nit         NIT del emisor, opcional (1 a 20 caracteres); se reserva para las reglas por NIT
 * @param importe     importe positivo con hasta 12 dígitos enteros y 2 decimales
 * @param tipo        tipo del movimiento
 */
record ElementoSugerenciaSolicitud(
        @NotBlank(message = "La clave es obligatoria")
        @Size(max = ElementoAClasificar.LARGO_MAXIMO_DE_LA_CLAVE,
                message = "La clave admite como máximo " + ElementoAClasificar.LARGO_MAXIMO_DE_LA_CLAVE + " caracteres")
        String clave,

        @NotBlank(message = "La descripción es obligatoria")
        @Size(max = ConsultaDeSugerencia.LARGO_MAXIMO_DE_LA_DESCRIPCION,
                message = "La descripción admite como máximo " + ConsultaDeSugerencia.LARGO_MAXIMO_DE_LA_DESCRIPCION
                        + " caracteres")
        String descripcion,

        @Size(min = 1, max = ConsultaDeSugerencia.LARGO_MAXIMO_DEL_COMERCIO,
                message = "El comercio debe tener entre 1 y " + ConsultaDeSugerencia.LARGO_MAXIMO_DEL_COMERCIO
                        + " caracteres")
        String comercio,

        @Size(min = 1, max = ConsultaDeSugerencia.LARGO_MAXIMO_DEL_NIT,
                message = "El NIT debe tener entre 1 y " + ConsultaDeSugerencia.LARGO_MAXIMO_DEL_NIT + " caracteres")
        String nit,

        @NotNull(message = "El importe es obligatorio")
        @Positive(message = "El importe debe ser mayor que cero")
        @Digits(integer = 12, fraction = 2,
                message = "El importe admite como máximo 12 dígitos enteros y 2 decimales")
        BigDecimal importe,

        @NotNull(message = "El tipo es obligatorio")
        TipoDeMovimiento tipo) {

    /** Convierte el elemento ya validado en el del dominio. */
    ElementoAClasificar comoElemento() {
        return new ElementoAClasificar(clave, new ConsultaDeSugerencia(descripcion, comercio, nit, importe, tipo));
    }
}
