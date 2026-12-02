package com.smartkash.finanzas.cuentas.puertos;

import com.smartkash.finanzas.cuentas.dominio.Cuenta;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Lo que los casos de uso necesitan de la base de datos, dicho en términos del negocio.
 *
 * <p>Qué es un puerto: una interfaz que describe una necesidad sin decir cómo se cumple.
 * El caso de uso depende de esta interfaz, no de PostgreSQL ni de JPA; el adaptador que la
 * implementa vive aparte. Así el caso de uso se prueba con un repositorio falso, sin base de
 * datos, y cambiar de tecnología de almacenamiento no obliga a tocarlo.</p>
 *
 * <p>Regla: todas las operaciones reciben el dueño, de modo que ninguna puede tocar cuentas
 * de otra persona.</p>
 */
public interface RepositorioCuentas {

    /**
     * Busca las cuentas de una persona, ordenadas por nombre.
     *
     * @param usuarioId         identificador del dueño de las cuentas
     * @param incluirArchivadas {@code true} para incluir también las archivadas; con
     *                          {@code false} quedan fuera desde la propia consulta
     * @return sus cuentas, o una lista vacía si no tiene ninguna; nunca incluye cuentas de otra
     *         persona
     */
    List<Cuenta> buscarCuentasUsuario(UUID usuarioId, boolean incluirArchivadas);

    /**
     * Busca una cuenta concreta de la persona.
     *
     * <p>Regla de seguridad: el dueño forma parte de la búsqueda. Una cuenta de otra persona da
     * el mismo resultado vacío que una que no existe.</p>
     *
     * @param usuarioId identificador del dueño, tomado del token de acceso
     * @param cuentaId  identificador de la cuenta
     * @return la cuenta, o vacío si no existe o no es suya
     */
    Optional<Cuenta> buscar(UUID usuarioId, UUID cuentaId);

    /**
     * Indica si la persona ya tiene una cuenta con ese nombre, sin distinguir mayúsculas.
     *
     * @param usuarioId identificador del dueño
     * @param nombre    nombre a comprobar
     * @return {@code true} si ya existe una cuenta suya con ese nombre
     */
    boolean existeNombre(UUID usuarioId, String nombre);

    /**
     * Indica si la persona tiene otra cuenta, distinta de la indicada, con ese nombre, sin
     * distinguir mayúsculas.
     *
     * <p>Para qué sirve: al renombrar, la propia cuenta no debe contar como conflicto. Así se
     * puede cambiar "ahorros" por "Ahorros" sin que la cuenta choque consigo misma.</p>
     *
     * @param usuarioId    identificador del dueño
     * @param nombre       nombre a comprobar
     * @param cuentaPropia la cuenta que se está renombrando, que no cuenta
     * @return {@code true} si otra cuenta suya ya usa ese nombre
     */
    boolean existeNombreEnOtraCuenta(UUID usuarioId, String nombre, UUID cuentaPropia);

    /**
     * Indica si la persona ya tiene una cuenta predeterminada.
     *
     * @param usuarioId identificador del dueño
     * @return {@code true} si alguna de sus cuentas es la predeterminada
     */
    boolean existePredeterminada(UUID usuarioId);

    /**
     * Guarda una cuenta nueva a nombre de la persona indicada.
     *
     * @param usuarioId identificador del dueño
     * @param cuenta    la cuenta a guardar
     * @return la cuenta tal como quedó guardada
     * @throws com.smartkash.finanzas.cuentas.dominio.ConflictoDeCuenta si, aun después de
     *         comprobarlo, otra operación simultánea ocupó el nombre o la plaza de predeterminada
     */
    Cuenta guardar(UUID usuarioId, Cuenta cuenta);

    /**
     * Guarda los cambios de una cuenta que ya existe, solo si nadie la cambió desde que se leyó.
     *
     * <p>Control de versión: la versión de la cuenta recibida es la que se leyó. El guardado solo
     * se hace si en la base sigue siendo esa misma, y entonces la sube en uno. Si otro cambio
     * llegó antes, se rechaza en lugar de pisarlo.</p>
     *
     * @param usuarioId identificador del dueño, tomado del token de acceso
     * @param cuenta    la cuenta con los cambios aplicados y la versión que se leyó
     * @return la cuenta tal como quedó guardada, con la versión nueva
     * @throws com.smartkash.finanzas.cuentas.dominio.CuentaNoEncontrada si la cuenta no existe o
     *         no es de esa persona
     * @throws com.smartkash.finanzas.cuentas.dominio.ConflictoDeCuenta si la versión ya no es la
     *         guardada, o si otra operación simultánea ocupó el nombre
     */
    Cuenta actualizar(UUID usuarioId, Cuenta cuenta);
}
