package com.smartkash.finanzas.movimientos.adaptadores.web;

import com.smartkash.finanzas.movimientos.aplicacion.CambiosDeMovimiento;
import com.smartkash.finanzas.movimientos.dominio.Comercio;
import com.smartkash.finanzas.movimientos.dominio.Movimiento;
import com.smartkash.nucleo.web.errores.ErrorCampo;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Cuerpo de la solicitud para editar un movimiento. Todos los campos son opcionales salvo la
 * versión, que es la que el cliente recibió al leerlo: un campo ausente conserva su valor.
 *
 * <p>Qué campos admite cada tipo lo decide el caso de uso, porque depende del movimiento
 * guardado. Aquí solo se valida la forma.</p>
 */
record EditarMovimientoSolicitud(
        @Positive(message = "El importe debe ser mayor que cero")
        @Digits(integer = Movimiento.DIGITOS_ENTEROS_DEL_IMPORTE, fraction = Movimiento.DECIMALES_DEL_IMPORTE,
                message = "El importe admite como máximo " + Movimiento.DIGITOS_ENTEROS_DEL_IMPORTE
                        + " dígitos enteros y " + Movimiento.DECIMALES_DEL_IMPORTE + " decimales")
        BigDecimal importe,

        LocalDate fecha,

        UUID categoriaId,

        @Size(max = Movimiento.LARGO_MAXIMO_DE_LA_DESCRIPCION,
                message = "La descripción admite como máximo " + Movimiento.LARGO_MAXIMO_DE_LA_DESCRIPCION
                        + " caracteres")
        String descripcion,

        @Size(max = Comercio.LARGO_MAXIMO_DEL_NOMBRE,
                message = "El comercio admite como máximo " + Comercio.LARGO_MAXIMO_DEL_NOMBRE + " caracteres")
        String comercio,

        @Size(max = Movimiento.MAXIMO_DE_LINEAS,
                message = "Un gasto lleva como máximo " + Movimiento.MAXIMO_DE_LINEAS + " líneas")
        List<@NotNull(message = "La línea no puede estar vacía") @Valid NuevaLineaSolicitud> lineas,

        @Size(max = Movimiento.LARGO_MAXIMO_DE_LAS_NOTAS,
                message = "Las notas admiten como máximo " + Movimiento.LARGO_MAXIMO_DE_LAS_NOTAS + " caracteres")
        String notas,

        @NotNull(message = "La versión es obligatoria")
        @PositiveOrZero(message = "La versión no puede ser negativa")
        Long version) {

    /**
     * Comprueba lo que las anotaciones no expresan: un texto enviado no puede estar en blanco,
     * unas líneas enviadas no pueden estar vacías y su suma no puede superar el importe máximo.
     *
     * @return los problemas encontrados; vacía si la solicitud es coherente
     */
    List<ErrorCampo> erroresDeContenido() {
        List<ErrorCampo> errores = new ArrayList<>();
        if (descripcion != null && descripcion.isBlank()) {
            errores.add(new ErrorCampo("descripcion", "La descripción no puede estar en blanco"));
        }
        if (comercio != null && comercio.isBlank()) {
            errores.add(new ErrorCampo("comercio", "El comercio no puede estar en blanco"));
        }
        if (lineas != null && lineas.isEmpty()) {
            errores.add(new ErrorCampo("lineas", "Un gasto lleva al menos una línea"));
        }
        if (lineas != null && lineas.stream().map(NuevaLineaSolicitud::valorTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add).compareTo(Movimiento.IMPORTE_MAXIMO) > 0) {
            errores.add(new ErrorCampo("lineas", "La suma de las líneas supera el importe máximo"));
        }
        return errores;
    }

    /** Convierte la solicitud en el dato de entrada de la edición. */
    CambiosDeMovimiento comoCambios() {
        return new CambiosDeMovimiento(importe, fecha, categoriaId, descripcion, comercio,
                lineas == null ? null : lineas.stream().map(NuevaLineaSolicitud::comoNuevaLinea).toList(),
                notas, version);
    }
}
