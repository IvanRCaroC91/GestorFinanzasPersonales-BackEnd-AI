package com.smartkash.finanzas.presupuestos.adaptadores.persistencia;

import org.springframework.data.repository.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Repositorio Spring Data para la tabla de presupuestos.
 * Define las consultas por propietario. Lo utiliza únicamente {@link RepositorioPresupuestosJpa}.
 */
interface PresupuestosSpringData extends Repository<PresupuestoEntidad, UUID> {

    /** Devuelve los presupuestos del dueño en un mes. */
    List<PresupuestoEntidad> findByUsuarioRefAndMes(UUID usuarioRef, LocalDate mes);

    /** Busca por identificador y dueño; una fila ajena equivale a una inexistente. */
    Optional<PresupuestoEntidad> findByIdAndUsuarioRef(UUID id, UUID usuarioRef);

    /** Indica si el dueño tiene presupuesto para esa categoría y ese mes. */
    boolean existsByUsuarioRefAndCategoriaIdAndMes(UUID usuarioRef, UUID categoriaId, LocalDate mes);

    /** Indica si existe una fila con ese identificador y ese dueño. */
    boolean existsByIdAndUsuarioRef(UUID id, UUID usuarioRef);

    /**
     * Elimina por identificador y dueño.
     *
     * @return número de filas eliminadas
     */
    long deleteByIdAndUsuarioRef(UUID id, UUID usuarioRef);

    /** Guarda una fila nueva en su propia transacción. */
    PresupuestoEntidad save(PresupuestoEntidad fila);

    /** Guarda los cambios y los envía a la base de datos de inmediato. */
    PresupuestoEntidad saveAndFlush(PresupuestoEntidad fila);
}
