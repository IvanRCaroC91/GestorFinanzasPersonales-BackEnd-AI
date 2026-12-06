package com.smartkash.finanzas.movimientos.adaptadores.web;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.smartkash.finanzas.movimientos.aplicacion.ComercioDelMes;
import com.smartkash.finanzas.movimientos.dominio.Comercio;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Representación de un comercio y su categoría por defecto en las respuestas de la API.
 * {@code totalMes} y {@code numeroMovimientos} solo se incluyen cuando se pide un mes.
 */
record ComercioRespuesta(UUID id, String nombre, UUID categoriaId, long version,
                         @JsonInclude(JsonInclude.Include.NON_NULL) BigDecimal totalMes,
                         @JsonInclude(JsonInclude.Include.NON_NULL) Long numeroMovimientos) {

    /** Convierte un comercio del dominio en su representación pública, sin datos del mes. */
    static ComercioRespuesta de(Comercio comercio) {
        return new ComercioRespuesta(comercio.id(), comercio.nombre(), comercio.categoriaId(), comercio.version(),
                null, null);
    }

    /** Convierte un comercio con su total del mes en su representación pública. */
    static ComercioRespuesta de(ComercioDelMes delMes) {
        Comercio comercio = delMes.comercio();
        return new ComercioRespuesta(comercio.id(), comercio.nombre(), comercio.categoriaId(), comercio.version(),
                delMes.delMes().total(), delMes.delMes().numeroMovimientos());
    }
}
