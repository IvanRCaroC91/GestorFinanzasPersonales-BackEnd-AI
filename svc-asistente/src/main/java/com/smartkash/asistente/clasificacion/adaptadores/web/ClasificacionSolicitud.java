package com.smartkash.asistente.clasificacion.adaptadores.web;

import com.smartkash.asistente.clasificacion.dominio.CategoriaCandidata;
import com.smartkash.asistente.clasificacion.dominio.ConsultaDeClasificacion;
import com.smartkash.asistente.clasificacion.dominio.TipoDeMovimiento;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * Cuerpo de la petición interna para clasificar un movimiento entre las categorías candidatas.
 *
 * @param descripcion texto del movimiento (1 a 500 caracteres)
 * @param comercio    nombre del comercio, opcional (1 a 100 caracteres)
 * @param importe     importe positivo con hasta 12 dígitos enteros y 2 decimales
 * @param tipo        {@code INGRESO} o {@code GASTO}
 * @param categorias  categorías candidatas del usuario para ese tipo
 */
record ClasificacionSolicitud(
        @NotBlank(message = "La descripción es obligatoria")
        @Size(max = ConsultaDeClasificacion.LARGO_MAXIMO_DE_LA_DESCRIPCION,
                message = "La descripción admite como máximo "
                        + ConsultaDeClasificacion.LARGO_MAXIMO_DE_LA_DESCRIPCION + " caracteres")
        String descripcion,

        @Size(min = 1, max = ConsultaDeClasificacion.LARGO_MAXIMO_DEL_COMERCIO,
                message = "El comercio debe tener entre 1 y "
                        + ConsultaDeClasificacion.LARGO_MAXIMO_DEL_COMERCIO + " caracteres")
        String comercio,

        @NotNull(message = "El importe es obligatorio")
        @Positive(message = "El importe debe ser mayor que cero")
        @Digits(integer = 12, fraction = 2,
                message = "El importe admite como máximo 12 dígitos enteros y 2 decimales")
        BigDecimal importe,

        @NotNull(message = "El tipo es obligatorio")
        TipoDeMovimiento tipo,

        @NotNull(message = "Las categorías son obligatorias")
        List<@NotNull(message = "La categoría no puede ser nula") @Valid CategoriaSolicitud> categorias) {

    /**
     * Categoría candidata recibida en la petición interna.
     *
     * @param id     identificador de la categoría
     * @param nombre nombre visible de la categoría
     */
    record CategoriaSolicitud(
            @NotNull(message = "El identificador es obligatorio")
            UUID id,
            @NotBlank(message = "El nombre es obligatorio")
            String nombre) {
    }

    /** Convierte la petición validada al modelo de dominio. */
    ConsultaDeClasificacion comoConsulta() {
        List<CategoriaCandidata> candidatas = categorias.stream()
                .map(categoria -> new CategoriaCandidata(categoria.id(), categoria.nombre()))
                .toList();
        return new ConsultaDeClasificacion(descripcion, comercio, importe, tipo, candidatas);
    }
}
