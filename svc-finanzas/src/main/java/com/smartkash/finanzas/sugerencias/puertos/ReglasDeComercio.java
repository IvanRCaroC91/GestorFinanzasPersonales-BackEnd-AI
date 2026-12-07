package com.smartkash.finanzas.sugerencias.puertos;

import java.util.Optional;
import java.util.UUID;

/**
 * Puerto de lectura de la regla del usuario: la categoría por defecto de cada uno de sus comercios.
 */
public interface ReglasDeComercio {

    /**
     * Busca el comercio del usuario por su nombre, sin distinguir mayúsculas ni espacios en los
     * extremos, y devuelve su categoría por defecto.
     *
     * @param usuarioId        propietario, tomado del token
     * @param nombreDeComercio nombre tal como lo escribe el usuario
     * @return la categoría por defecto, o vacío si el usuario no tiene ese comercio
     */
    Optional<UUID> categoriaPorDefecto(UUID usuarioId, String nombreDeComercio);
}
