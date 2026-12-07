package com.smartkash.finanzas.movimientos.adaptadores.persistencia;

import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Repositorio Spring Data para las tablas de movimientos y de líneas. Lo utiliza únicamente
 * {@link RepositorioMovimientosJpa}.
 */
interface MovimientosSpringData extends Repository<MovimientoEntidad, UUID> {

    /** Busca por identificador y dueño; una fila ajena equivale a una inexistente. */
    Optional<MovimientoEntidad> findByIdAndUsuarioRef(UUID id, UUID usuarioRef);

    /** Indica si existe la fila del dueño. */
    boolean existsByIdAndUsuarioRef(UUID id, UUID usuarioRef);

    /**
     * Guarda los cambios de una fila existente y los envía a la base en el acto. Si la versión
     * guardada ya no es la de la entidad, lanza {@code OptimisticLockingFailureException}.
     */
    MovimientoEntidad saveAndFlush(MovimientoEntidad movimiento);

    /**
     * Borra todas las líneas de un movimiento con una sola sentencia, que se ejecuta en el acto.
     *
     * @return número de líneas borradas
     */
    @Modifying
    @Query("delete from LineaMovimientoEntidad l where l.movimientoId = :movimiento")
    int eliminarLineas(@Param("movimiento") UUID movimiento);

    /** Devuelve las líneas de los movimientos indicados, ordenadas por movimiento y número. */
    @Query("select l from LineaMovimientoEntidad l where l.movimientoId in :movimientos "
            + "order by l.movimientoId, l.numero")
    List<LineaMovimientoEntidad> lineasDe(@Param("movimientos") Collection<UUID> movimientos);

    /**
     * Elimina por identificador y dueño con una sola sentencia; la base de datos borra las
     * líneas en cascada.
     *
     * @return número de filas eliminadas
     */
    @Modifying
    @Query("delete from MovimientoEntidad m where m.id = :id and m.usuarioRef = :usuarioRef")
    int eliminar(@Param("id") UUID id, @Param("usuarioRef") UUID usuarioRef);
}
