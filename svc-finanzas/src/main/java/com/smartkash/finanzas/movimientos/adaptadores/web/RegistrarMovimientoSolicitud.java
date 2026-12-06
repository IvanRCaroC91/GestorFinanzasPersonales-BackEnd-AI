package com.smartkash.finanzas.movimientos.adaptadores.web;

import com.smartkash.finanzas.movimientos.aplicacion.NuevoGasto;
import com.smartkash.finanzas.movimientos.aplicacion.NuevoIngreso;
import com.smartkash.finanzas.movimientos.dominio.Comercio;
import com.smartkash.finanzas.movimientos.dominio.Movimiento;
import com.smartkash.finanzas.movimientos.dominio.TipoDeMovimiento;
import com.smartkash.nucleo.web.errores.ErrorCampo;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Cuerpo de la solicitud para registrar un ingreso o un gasto.
 *
 * <p>Las anotaciones validan la forma de cada campo. Qué campos son obligatorios o están
 * prohibidos depende del tipo y se comprueba en {@link #erroresSegunElTipo()}: el ingreso lleva
 * importe, categoría y descripción, sin comercio ni líneas; el gasto lleva comercio y líneas, y
 * su importe es la suma de ellas, así que no se envía.</p>
 */
record RegistrarMovimientoSolicitud(
        @NotNull(message = "El tipo es obligatorio")
        TipoDeMovimiento tipo,

        @Positive(message = "El importe debe ser mayor que cero")
        @Digits(integer = Movimiento.DIGITOS_ENTEROS_DEL_IMPORTE, fraction = Movimiento.DECIMALES_DEL_IMPORTE,
                message = "El importe admite como máximo " + Movimiento.DIGITOS_ENTEROS_DEL_IMPORTE
                        + " dígitos enteros y " + Movimiento.DECIMALES_DEL_IMPORTE + " decimales")
        BigDecimal importe,

        @NotNull(message = "La fecha es obligatoria")
        LocalDate fecha,

        UUID categoriaId,

        @Size(max = Movimiento.LARGO_MAXIMO_DE_LA_DESCRIPCION,
                message = "La descripción admite como máximo " + Movimiento.LARGO_MAXIMO_DE_LA_DESCRIPCION
                        + " caracteres")
        String descripcion,

        @Size(max = Comercio.LARGO_MAXIMO_DEL_NOMBRE,
                message = "El comercio admite como máximo " + Comercio.LARGO_MAXIMO_DEL_NOMBRE + " caracteres")
        String comercio,

        UUID categoriaComercioId,

        @Size(max = Movimiento.MAXIMO_DE_LINEAS,
                message = "Un gasto lleva como máximo " + Movimiento.MAXIMO_DE_LINEAS + " líneas")
        List<@NotNull(message = "La línea no puede estar vacía") @Valid NuevaLineaSolicitud> lineas,

        @Size(max = Movimiento.LARGO_MAXIMO_DE_LAS_NOTAS,
                message = "Las notas admiten como máximo " + Movimiento.LARGO_MAXIMO_DE_LAS_NOTAS + " caracteres")
        String notas) {

    /**
     * Comprueba los campos que exige o prohíbe el tipo y que la suma de las líneas no supere el
     * importe máximo. Se llama después de la validación de forma.
     *
     * @return los problemas encontrados; vacía si la solicitud es coherente
     */
    List<ErrorCampo> erroresSegunElTipo() {
        List<ErrorCampo> errores = new ArrayList<>();
        if (tipo == TipoDeMovimiento.INGRESO) {
            exigir(errores, importe != null, "importe", "El importe es obligatorio en un ingreso");
            exigir(errores, categoriaId != null, "categoriaId", "La categoría es obligatoria en un ingreso");
            exigir(errores, descripcion != null && !descripcion.isBlank(), "descripcion",
                    "La descripción es obligatoria en un ingreso");
            exigir(errores, comercio == null, "comercio", "Un ingreso no lleva comercio");
            exigir(errores, categoriaComercioId == null, "categoriaComercioId", "Un ingreso no lleva comercio");
            exigir(errores, lineas == null, "lineas", "Un ingreso no lleva líneas");
        } else {
            exigir(errores, comercio != null && !comercio.isBlank(), "comercio",
                    "El comercio es obligatorio en un gasto");
            exigir(errores, lineas != null && !lineas.isEmpty(), "lineas", "Un gasto lleva al menos una línea");
            exigir(errores, importe == null, "importe", "En un gasto el importe es la suma de las líneas y no se envía");
            exigir(errores, categoriaId == null, "categoriaId", "En un gasto la categoría va en cada línea");
            exigir(errores, lineas == null || sumaDeLasLineas().compareTo(Movimiento.IMPORTE_MAXIMO) <= 0, "lineas",
                    "La suma de las líneas supera el importe máximo");
        }
        return errores;
    }

    /** Convierte la solicitud en el dato de entrada del registro de un ingreso. */
    NuevoIngreso comoIngreso() {
        return new NuevoIngreso(importe, fecha, categoriaId, descripcion, notas);
    }

    /** Convierte la solicitud en el dato de entrada del registro de un gasto. */
    NuevoGasto comoGasto() {
        return new NuevoGasto(fecha, comercio, categoriaComercioId, descripcion, notas,
                lineas.stream().map(NuevaLineaSolicitud::comoNuevaLinea).toList());
    }

    private BigDecimal sumaDeLasLineas() {
        return lineas.stream().map(NuevaLineaSolicitud::valorTotal).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static void exigir(List<ErrorCampo> errores, boolean cumple, String campo, String mensaje) {
        if (!cumple) {
            errores.add(new ErrorCampo(campo, mensaje));
        }
    }
}
