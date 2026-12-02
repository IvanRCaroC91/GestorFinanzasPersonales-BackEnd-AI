package com.smartkash.finanzas.cuentas.adaptadores.persistencia;

import org.springframework.data.repository.Repository;

import java.util.List;
import java.util.Optional;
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
     * Igual que la anterior, pero sin las filas archivadas: "encuentra por usuarioRef y con
     * archivada en falso, ordenado por nombre". El filtro va en la consulta, no en memoria.
     *
     * @param usuarioRef identificador del dueño
     * @return sus filas activas; vacía si no tiene
     */
    List<CuentaEntidad> findByUsuarioRefAndArchivadaFalseOrderByNombreAsc(UUID usuarioRef);

    /**
     * Busca una fila por su identificador y su dueño a la vez: "encuentra por id y por
     * usuarioRef". Una fila de otro dueño no aparece, igual que una que no existe.
     *
     * @param id         identificador de la cuenta
     * @param usuarioRef identificador del dueño
     * @return la fila, o vacío si no existe o no es de ese dueño
     */
    Optional<CuentaEntidad> findByIdAndUsuarioRef(UUID id, UUID usuarioRef);

    /**
     * Indica si existe una fila con ese identificador y ese dueño, sin traerla.
     *
     * @param id         identificador de la cuenta
     * @param usuarioRef identificador del dueño
     * @return {@code true} si existe y es de ese dueño
     */
    boolean existsByIdAndUsuarioRef(UUID id, UUID usuarioRef);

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
     * Indica si el dueño tiene otra fila, distinta de la indicada, con ese nombre, sin
     * distinguir mayúsculas: "existe por usuarioRef, por nombre ignorando mayúsculas y con id
     * distinto". Sirve para renombrar sin que la cuenta choque consigo misma.
     *
     * @param usuarioRef identificador del dueño
     * @param nombre     nombre a comprobar
     * @param id         la fila que no cuenta
     * @return {@code true} si otra fila suya usa ese nombre
     */
    boolean existsByUsuarioRefAndNombreIgnoreCaseAndIdNot(UUID usuarioRef, String nombre, UUID id);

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
     * <p>Detalle: Spring Data sabe que la fila es nueva porque su versión es {@code null}, y la
     * inserta directamente.</p>
     *
     * @param fila la fila a guardar
     * @return la fila guardada
     */
    CuentaEntidad save(CuentaEntidad fila);

    /**
     * Guarda los cambios de una fila existente y los envía a la base de datos en el acto
     * ("flush"), sin esperar a que termine la transacción. Spring Data trae este método ya
     * hecho.
     *
     * <p>Por qué con flush: así el {@code UPDATE} se ejecuta dentro de esta llamada, y si el
     * bloqueo optimista o un índice único lo rechazan, el error sale aquí, donde el adaptador
     * puede atraparlo y traducirlo. Sin flush saldría más tarde, al confirmar.</p>
     *
     * @param fila la fila con los cambios y la versión que se leyó
     * @return la fila guardada, con la versión ya subida
     */
    CuentaEntidad saveAndFlush(CuentaEntidad fila);
}
