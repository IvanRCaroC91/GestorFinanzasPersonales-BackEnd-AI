package com.smartkash.finanzas.categorias.adaptadores.persistencia;

import com.smartkash.finanzas.categorias.dominio.Categoria;
import com.smartkash.finanzas.categorias.dominio.CategoriaNoEncontrada;
import com.smartkash.finanzas.categorias.dominio.ConflictoDeCategoria;
import com.smartkash.finanzas.categorias.dominio.TipoDeCategoria;
import com.smartkash.finanzas.categorias.puertos.RepositorioCategorias;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Adaptador de persistencia que implementa el puerto {@link RepositorioCategorias} con JPA.
 * Convierte entre {@code CategoriaEntidad} y {@code Categoria}, filtra siempre por propietario
 * y traduce los errores de la base de datos a excepciones del dominio.
 */
@Repository
class RepositorioCategoriasJpa implements RepositorioCategorias {

    /** Índice único de nombre por usuario y tipo. */
    private static final String INDICE_DE_NOMBRE = "idx_categorias_nombre";

    private final CategoriasSpringData categorias;

    RepositorioCategoriasJpa(CategoriasSpringData categorias) {
        this.categorias = categorias;
    }

    /**
     * Inserta las categorías iniciales una sola vez por usuario. El registro del usuario y las
     * categorías se confirman en la misma transacción.
     */
    @Override
    @Transactional
    public void sembrarSiFalta(UUID usuarioId, List<Categoria> iniciales) {
        if (categorias.marcarComoSembrado(usuarioId) == 1) {
            categorias.saveAll(iniciales.stream()
                    .map(categoria -> aEntidad(usuarioId, categoria, null))
                    .toList());
        }
    }

    /** Lista las categorías del usuario. */
    @Override
    public List<Categoria> listar(UUID usuarioId) {
        return categorias.findByUsuarioRef(usuarioId).stream()
                .map(RepositorioCategoriasJpa::aDominio)
                .toList();
    }

    /** Busca una categoría del usuario; vacío si no existe o pertenece a otro. */
    @Override
    public Optional<Categoria> buscar(UUID usuarioId, UUID categoriaId) {
        return categorias.findByIdAndUsuarioRef(categoriaId, usuarioId)
                .map(RepositorioCategoriasJpa::aDominio);
    }

    /** Indica si el nombre ya existe para el usuario y el tipo, sin distinguir mayúsculas. */
    @Override
    public boolean existeNombre(UUID usuarioId, TipoDeCategoria tipo, String nombre, UUID excepto) {
        return excepto == null
                ? categorias.existsByUsuarioRefAndTipoAndNombreIgnoreCase(usuarioId, tipo.name(), nombre)
                : categorias.existsByUsuarioRefAndTipoAndNombreIgnoreCaseAndIdNot(
                usuarioId, tipo.name(), nombre, excepto);
    }

    /**
     * Guarda una categoría nueva.
     *
     * @throws ConflictoDeCategoria si el nombre ya existe para el usuario y el tipo
     */
    @Override
    public Categoria guardar(UUID usuarioId, Categoria categoria) {
        try {
            return aDominio(categorias.save(aEntidad(usuarioId, categoria, null)));
        } catch (DataIntegrityViolationException error) {
            throw traducir(error);
        }
    }

    /**
     * Guarda los cambios de una categoría con control de versión.
     *
     * <p>Delimita su propia transacción: no debe invocarse dentro de otra, porque los errores
     * de confirmación quedarían fuera de la traducción.</p>
     *
     * @throws CategoriaNoEncontrada si la categoría no existe o no es del usuario
     * @throws ConflictoDeCategoria  si la versión está desactualizada o el nombre ya existe
     */
    @Override
    @Transactional
    public Categoria actualizar(UUID usuarioId, Categoria categoria) {
        if (!categorias.existsByIdAndUsuarioRef(categoria.id(), usuarioId)) {
            throw new CategoriaNoEncontrada();
        }
        try {
            return aDominio(categorias.saveAndFlush(aEntidad(usuarioId, categoria, categoria.version())));
        } catch (OptimisticLockingFailureException error) {
            throw ConflictoDeCategoria.versionDesactualizada(error);
        } catch (DataIntegrityViolationException error) {
            throw traducir(error);
        }
    }

    /** Indica si algún movimiento, línea, comercio o presupuesto del usuario usa la categoría. */
    @Override
    @Transactional(readOnly = true)
    public boolean enUso(UUID usuarioId, UUID categoriaId) {
        return categorias.estaEnUso(usuarioId, categoriaId);
    }

    /**
     * Elimina la categoría del usuario. Las tablas que la usan tienen clave foránea hacia ella:
     * si alguien empezó a usarla justo después de comprobarlo, la base rechaza el borrado y se
     * responde con el mismo conflicto de categoría en uso.
     *
     * @throws ConflictoDeCategoria si la base de datos la ve en uso
     */
    @Override
    @Transactional
    public boolean eliminar(UUID usuarioId, UUID categoriaId) {
        try {
            return categorias.eliminar(categoriaId, usuarioId) == 1;
        } catch (DataIntegrityViolationException error) {
            throw ConflictoDeCategoria.enUso(error);
        }
    }

    /** Traduce la violación del índice de nombres; cualquier otra se devuelve sin cambios. */
    private static RuntimeException traducir(DataIntegrityViolationException error) {
        String causa = String.valueOf(error.getMostSpecificCause().getMessage());
        if (causa.contains(INDICE_DE_NOMBRE)) {
            return ConflictoDeCategoria.nombreRepetido(error);
        }
        return error;
    }

    private static Categoria aDominio(CategoriaEntidad fila) {
        return new Categoria(fila.id(), TipoDeCategoria.valueOf(fila.tipo()), fila.nombre(),
                fila.color(), fila.icono(), fila.version());
    }

    private static CategoriaEntidad aEntidad(UUID usuarioId, Categoria categoria, Long version) {
        return new CategoriaEntidad(
                categoria.id(), usuarioId, categoria.tipo().name(), categoria.nombre(),
                categoria.color(), categoria.icono(), version);
    }
}