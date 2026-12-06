package com.smartkash.finanzas.movimientos.adaptadores.web;

import com.smartkash.finanzas.movimientos.dominio.Comercio;

import java.util.UUID;

/**
 * Representación de un comercio y su categoría por defecto en las respuestas de la API.
 */
record ComercioRespuesta(UUID id, String nombre, UUID categoriaId, long version) {

    /** Convierte un comercio del dominio en su representación pública. */
    static ComercioRespuesta de(Comercio comercio) {
        return new ComercioRespuesta(comercio.id(), comercio.nombre(), comercio.categoriaId(), comercio.version());
    }
}
