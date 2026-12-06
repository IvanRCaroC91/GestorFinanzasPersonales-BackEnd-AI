package com.smartkash.finanzas.presupuestos.puertos;

import com.smartkash.finanzas.presupuestos.dominio.ConflictoDePresupuesto;
import com.smartkash.finanzas.presupuestos.dominio.Presupuesto;
import com.smartkash.finanzas.presupuestos.dominio.PresupuestoNoEncontrado;

import java.time.YearMonth;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Puerto de salida para guardar y consultar presupuestos.
 * Todas las operaciones se limitan al propietario indicado.
 */
public interface RepositorioPresupuestos {

    /** Lista los presupuestos del usuario en un mes. */
    List<Presupuesto> listar(UUID usuarioId, YearMonth mes);

    /** Busca un presupuesto del usuario; vacío si no existe o es de otro. */
    Optional<Presupuesto> buscar(UUID usuarioId, UUID presupuestoId);

    /** Indica si el usuario ya tiene presupuesto para esa categoría y ese mes. */
    boolean existe(UUID usuarioId, UUID categoriaId, YearMonth mes);

    /**
     * Guarda un presupuesto nuevo.
     *
     * @throws ConflictoDePresupuesto si ya existe uno para esa categoría y ese mes
     */
    Presupuesto guardar(UUID usuarioId, Presupuesto presupuesto);

    /**
     * Guarda el cambio de límite con control de versión.
     *
     * @throws PresupuestoNoEncontrado si no existe o no es del usuario
     * @throws ConflictoDePresupuesto  si la versión está desactualizada
     */
    Presupuesto actualizar(UUID usuarioId, Presupuesto presupuesto);

    /**
     * Elimina un presupuesto del usuario.
     *
     * @return {@code true} si existía y se eliminó
     */
    boolean eliminar(UUID usuarioId, UUID presupuestoId);
}