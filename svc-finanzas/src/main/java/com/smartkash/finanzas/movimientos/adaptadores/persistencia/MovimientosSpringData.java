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
