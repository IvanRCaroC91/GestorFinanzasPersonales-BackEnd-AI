package com.smartkash.finanzas.categorias.adaptadores.web;

import com.smartkash.finanzas.categorias.dominio.Categoria;
import com.smartkash.finanzas.categorias.dominio.TipoDeCategoria;

import java.util.UUID;

/**
 * Representación de una categoría en las respuestas de la API.
 */
record CategoriaRespuesta(UUID id, TipoDeCategoria tipo, String nombre, long version) {

    /** Convierte una categoría del dominio en su representación pública. */
    static CategoriaRespuesta de(Categoria categoria) {
        return new CategoriaRespuesta(categoria.id(), categoria.tipo(), categoria.nombre(), categoria.version());
    }
}