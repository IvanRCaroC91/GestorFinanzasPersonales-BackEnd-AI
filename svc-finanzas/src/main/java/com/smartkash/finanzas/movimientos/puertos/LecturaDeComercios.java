package com.smartkash.finanzas.movimientos.puertos;

import com.smartkash.finanzas.movimientos.dominio.Comercio;

import java.util.Optional;
import java.util.UUID;

/**
 * Puerto de solo lectura de los comercios del usuario. Lo usan las áreas que consultan la
 * categoría por defecto de un comercio sin poder modificarla, como la sugerencia de categoría.
 */
public interface LecturaDeComercios {

    /**
     * Busca un comercio del usuario por su nombre, sin distinguir mayúsculas ni espacios en los
     * extremos.
     *
     * @param usuarioId propietario, tomado del token
     * @param nombre    nombre del comercio
     * @return el comercio, o vacío si el usuario no tiene ninguno con ese nombre
     */
    Optional<Comercio> buscarPorNombre(UUID usuarioId, String nombre);
}
