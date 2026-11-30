package com.smartkash.finanzas.cuentas.adaptadores.persistencia;

import org.springframework.data.repository.Repository;

import java.util.List;
import java.util.UUID;

/**
 * Consultas sobre la tabla de cuentas.
 *
 * <p>Qué es: una interfaz de Spring Data. No tiene clase que la implemente: Spring crea el
 * código al arrancar, a partir del nombre de cada metodo. Solo la usa
 * {@link RepositorioCuentasJpa}.</p>
 */

interface CuentasSpringData extends Repository<CuentaEntidad, UUID> {

    /**
     * Busca las filas de un dueño ordenadas por nombre. Spring deduce la consulta del nombre del
     * metodo: "encuentra por usuarioRef, ordenado por nombre ascendente".
     *
     * @param usuarioRef identificador del dueño
     * @return sus filas; vacía si no tiene
     */

    List<CuentaEntidad> findByUsuarioRefOrderByNombreAsc (UUID usuarioRef);

    /**
     * Indica si el dueño tiene una fila con ese nombre, sin distinguir mayúsculas. Spring lo lee
     * como "existe por usuarioRef y por nombre, ignorando mayúsculas".
     *
     * @param usuarioRef identificador del dueño
     * @param nombre     nombre a comprobar
     * @return {@code true} si existe
     */
    boolean existsByUsuarioRefAndNombreIgnoreCase(UUID usuarioRef, String nombre);

    /**
     * Indica si el dueño tiene alguna fila marcada como predeterminada.
     *
     * @param usuarioRef identificador del dueño
     * @return {@code true} si existe
     */
    boolean existsByUsuarioRefAndPredeterminadaTrue(UUID usuarioRef);

    /**
     * Guarda una fila nueva. Spring Data trae este método ya hecho, con su propia transacción:
     * la fila se inserta y se confirma dentro de esta llamada, así que si un índice único la
     * rechaza, el error sale aquí y el adaptador puede atraparlo.
     *
     * <p>Detalle: como el identificador ya viene asignado, Spring Data no sabe si la fila es
     * nueva y primero la busca por identificador; al no encontrarla, la inserta.</p>
     *
     * @param fila la fila a guardar
     * @return la fila guardada
     */
    CuentaEntidad save(CuentaEntidad fila);
}
