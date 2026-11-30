package com.smartkash.finanzas.cuentas.puertos;

import com.smartkash.finanzas.cuentas.dominio.Cuenta;

import java.util.List;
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
     * Busca todas las cuentas de una persona, incluidas las archivadas, ordenadas por nombre.
     *
     * @param usuarioId identificador del dueño de las cuentas
     * @return sus cuentas, o una lista vacía si no tiene ninguna; nunca incluye cuentas de otra
     *         persona
     */
    List<Cuenta> buscarCuentasUsuario(UUID usuarioId);

    /**
     * Indica si la persona ya tiene una cuenta con ese nombre, sin distinguir mayúsculas.
     *
     * @param usuarioId identificador del dueño
     * @param nombre    nombre a comprobar
     * @return {@code true} si ya existe una cuenta suya con ese nombre
     */
    boolean existeNombre(UUID usuarioId, String nombre);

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
}
