package com.smartkash.finanzas.categorias.puertos;

import com.smartkash.finanzas.categorias.dominio.Categoria;
import com.smartkash.finanzas.categorias.dominio.TipoDeCategoria;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Lo que los casos de uso necesitan de la base de datos.
 *
 * <p>Qué es una {@code interface}: un contrato con métodos sin cuerpo. Los casos de uso
 * dependen de este contrato y no de PostgreSQL, por eso se pueden probar con un repositorio
 * falso en memoria.</p>
 *
 * <p>Regla: todas las operaciones reciben el dueño.</p>
 */
public interface RepositorioCategorias {

    /**
     * Guarda las categorías iniciales solo si la persona nunca las recibió. Debe hacerse en
     * una sola operación, para que dos peticiones simultáneas no las dupliquen.
     */
    void sembrarSiFalta(UUID usuarioId, List<Categoria> iniciales);

    /** Lista todas las categorías de la persona. */
    List<Categoria> listar(UUID usuarioId);

    /** Una categoría de la persona; vacío si no existe o no es suya. */
    Optional<Categoria> buscar(UUID usuarioId, UUID categoriaId);

    /**
     * Indica si ya usa ese nombre en ese tipo, sin distinguir mayúsculas.
     *
     * @param excepto categoría que no cuenta (la que se está renombrando); nulo al crear
     */
    boolean existeNombre(UUID usuarioId, TipoDeCategoria tipo, String nombre, UUID excepto);

    /** Guarda una categoría nueva. */
    Categoria guardar(UUID usuarioId, Categoria categoria);

    /** Guarda cambios solo si nadie la modificó desde que se leyó. */
    Categoria actualizar(UUID usuarioId, Categoria categoria);

    /**
     * Indica si la categoría la usa algún movimiento (también anulado), línea de gasto, comercio
     * o presupuesto de la persona.
     */
    boolean enUso(UUID usuarioId, UUID categoriaId);

    /**
     * Elimina la categoría de la persona.
     *
     * @return {@code true} si existía y se eliminó; {@code false} si no existe o no es suya
     * @throws com.smartkash.finanzas.categorias.dominio.ConflictoDeCategoria si la base de datos
     *         la ve en uso al borrarla
     */
    boolean eliminar(UUID usuarioId, UUID categoriaId);
}