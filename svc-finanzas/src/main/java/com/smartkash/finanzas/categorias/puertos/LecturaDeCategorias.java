package com.smartkash.finanzas.categorias.puertos;

import com.smartkash.finanzas.categorias.dominio.Categoria;

import java.util.List;
import java.util.UUID;

/**
 * Puerto de solo lectura de las categorías del usuario. Lo usan las áreas que consultan
 * categorías sin poder modificarlas, como la sugerencia de categoría.
 */
public interface LecturaDeCategorias {

    /**
     * Lista todas las categorías de la persona, de ingreso y de gasto.
     *
     * @param usuarioId propietario, tomado del token
     * @return sus categorías; vacía si nunca las recibió
     */
    List<Categoria> listar(UUID usuarioId);
}
