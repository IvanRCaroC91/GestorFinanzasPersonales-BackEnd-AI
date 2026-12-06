package com.smartkash.finanzas.categorias.adaptadores.web;

import com.smartkash.finanzas.categorias.aplicacion.CambiosDeCategoria;
import com.smartkash.finanzas.categorias.dominio.Categoria;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/**
 * Cuerpo de la solicitud para cambiar una categoría. Nombre, color e ícono son opcionales, pero
 * hay que enviar al menos uno; la versión es obligatoria. El tipo no se puede cambiar.
 */
record ActualizarCategoriaSolicitud(
        @Pattern(regexp = "(?s).*\\S.*", message = "El nombre no puede estar vacío")
        @Size(max = Categoria.LARGO_MAXIMO_DEL_NOMBRE,
                message = "El nombre admite como máximo " + Categoria.LARGO_MAXIMO_DEL_NOMBRE + " caracteres")
        String nombre,

        @Pattern(regexp = Categoria.PATRON_DEL_COLOR, message = Categoria.MENSAJE_COLOR_INVALIDO)
        String color,

        @Pattern(regexp = Categoria.PATRON_DEL_ICONO, message = Categoria.MENSAJE_ICONO_INVALIDO)
        String icono,

        @NotNull(message = "La versión es obligatoria")
        @PositiveOrZero(message = "La versión no puede ser negativa")
        Long version) {

    /** Exige al menos un cambio; un cuerpo con solo la versión se rechaza con 400. */
    @AssertTrue(message = "Indica al menos un cambio: nombre, color o icono")
    boolean isConCambios() {
        return nombre != null || color != null || icono != null;
    }

    /** Convierte la solicitud en el comando del caso de uso. */
    CambiosDeCategoria aCambios() {
        return new CambiosDeCategoria(nombre, color, icono, version);
    }
}
