package com.smartkash.finanzas.categorias.adaptadores.persistencia;

import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Repositorio Spring Data para la tabla de categorías.
 * Define las consultas por propietario y la inserción atómica del registro de siembra.
 * Lo utiliza únicamente {@link RepositorioCategoriasJpa}.
 */
interface CategoriasSpringData extends Repository<CategoriaEntidad, UUID> {

    /** Devuelve todas las filas del dueño. */
    List<CategoriaEntidad> findByUsuarioRef(UUID usuarioRef);

    /** Busca por identificador y dueño; una fila ajena equivale a una inexistente. */
    Optional<CategoriaEntidad> findByIdAndUsuarioRef(UUID id, UUID usuarioRef);

    /** Indica si existe una fila con ese identificador y ese dueño. */
    boolean existsByIdAndUsuarioRef(UUID id, UUID usuarioRef);

    /** Indica si el dueño ya usa ese nombre en ese tipo, sin distinguir mayúsculas. */
    boolean existsByUsuarioRefAndTipoAndNombreIgnoreCase(UUID usuarioRef, String tipo, String nombre);

    /** Igual que la anterior, excluyendo la fila indicada; se usa al renombrar. */
    boolean existsByUsuarioRefAndTipoAndNombreIgnoreCaseAndIdNot(
            UUID usuarioRef, String tipo, String nombre, UUID id);

    /**
     * Registra al usuario como sembrado si aún no lo estaba. Es atómico: ante peticiones
     * simultáneas solo una inserta.
     *
     * @return 1 si insertó el registro; 0 si ya existía
     */
    @Modifying
    @Query(value = "INSERT INTO usuarios_sembrados (usuario_ref) VALUES (:usuario) ON CONFLICT DO NOTHING",
            nativeQuery = true)
    int marcarComoSembrado(@Param("usuario") UUID usuario);

    /**
     * Indica si alguna fila del dueño hace referencia a la categoría. Son las mismas tablas que
     * tienen clave foránea hacia {@code categorias}.
     */
    @Query(value = """
            SELECT EXISTS (SELECT 1 FROM movimientos WHERE usuario_ref = :usuario AND categoria_id = :categoria)
                OR EXISTS (SELECT 1 FROM lineas_movimiento WHERE usuario_ref = :usuario AND categoria_id = :categoria)
                OR EXISTS (SELECT 1 FROM comercios WHERE usuario_ref = :usuario AND categoria_id = :categoria)
                OR EXISTS (SELECT 1 FROM presupuestos WHERE usuario_ref = :usuario AND categoria_id = :categoria)
            """, nativeQuery = true)
    boolean estaEnUso(@Param("usuario") UUID usuario, @Param("categoria") UUID categoria);

    /**
     * Borra la categoría del dueño con una sentencia SQL directa, para que una clave foránea
     * violada falle aquí mismo y no al confirmar la transacción.
     *
     * @return número de filas eliminadas
     */
    @Modifying
    @Query(value = "DELETE FROM categorias WHERE id = :id AND usuario_ref = :usuario", nativeQuery = true)
    int eliminar(@Param("id") UUID id, @Param("usuario") UUID usuario);

    /** Guarda varias filas dentro de la transacción en curso. */
    List<CategoriaEntidad> saveAll(Iterable<CategoriaEntidad> filas);

    /** Guarda una fila nueva en su propia transacción. */
    CategoriaEntidad save(CategoriaEntidad fila);

    /** Guarda los cambios y los envía a la base de datos de inmediato. */
    CategoriaEntidad saveAndFlush(CategoriaEntidad fila);
}