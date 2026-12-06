package com.smartkash.finanzas.movimientos.adaptadores.persistencia;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Repositorio Spring Data para la tabla de comercios. Lo utilizan únicamente los adaptadores
 * de este paquete.
 */
interface ComerciosSpringData extends Repository<ComercioEntidad, UUID> {

    /** Devuelve todos los comercios del dueño. */
    List<ComercioEntidad> findByUsuarioRef(UUID usuarioRef);

    /**
     * Devuelve los comercios del dueño cuyo nombre contiene el texto, sin distinguir
     * mayúsculas. Spring Data escapa los comodines {@code %} y {@code _} del texto.
     */
    List<ComercioEntidad> findByUsuarioRefAndNombreContainingIgnoreCase(UUID usuarioRef, String texto);

    /** Busca por identificador y dueño; una fila ajena equivale a una inexistente. */
    Optional<ComercioEntidad> findByIdAndUsuarioRef(UUID id, UUID usuarioRef);

    /** Devuelve los comercios del dueño con esos identificadores. */
    List<ComercioEntidad> findByUsuarioRefAndIdIn(UUID usuarioRef, Collection<UUID> ids);

    /**
     * Busca por nombre exacto sin distinguir mayúsculas, con la misma expresión
     * {@code lower(nombre)} que el índice único, para que la base pueda usarlo.
     */
    @Query("select c from ComercioEntidad c where c.usuarioRef = :usuarioRef and lower(c.nombre) = lower(:nombre)")
    Optional<ComercioEntidad> buscarPorNombre(@Param("usuarioRef") UUID usuarioRef, @Param("nombre") String nombre);

    /** Indica si existe una fila con ese identificador y ese dueño. */
    boolean existsByIdAndUsuarioRef(UUID id, UUID usuarioRef);

    /** Guarda una fila nueva en su propia transacción. */
    ComercioEntidad save(ComercioEntidad fila);

    /** Guarda los cambios y los envía a la base de datos de inmediato. */
    ComercioEntidad saveAndFlush(ComercioEntidad fila);
}
