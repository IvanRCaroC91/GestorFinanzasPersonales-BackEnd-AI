package com.smartkash.finanzas.movimientos.adaptadores.persistencia;

import com.smartkash.finanzas.movimientos.dominio.Comercio;
import com.smartkash.finanzas.movimientos.dominio.ComercioNoEncontrado;
import com.smartkash.finanzas.movimientos.dominio.ConflictoDeComercio;
import com.smartkash.finanzas.movimientos.puertos.RepositorioComercios;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Adaptador de persistencia que implementa el puerto {@link RepositorioComercios} con JPA.
 * Filtra siempre por propietario y traduce los errores de la base de datos a excepciones
 * del dominio.
 */
@Repository
class RepositorioComerciosJpa implements RepositorioComercios {

    /** Índice único del nombre por usuario, sin distinguir mayúsculas. */
    private static final String RESTRICCION_NOMBRE = "uq_comercios_nombre";

    private final ComerciosSpringData comercios;

    RepositorioComerciosJpa(ComerciosSpringData comercios) {
        this.comercios = comercios;
    }

    /** Lista los comercios del usuario, filtrados por texto si se indica. */
    @Override
    public List<Comercio> listar(UUID usuarioId, String texto) {
        List<ComercioEntidad> filas = texto == null
                ? comercios.findByUsuarioRef(usuarioId)
                : comercios.findByUsuarioRefAndNombreContainingIgnoreCase(usuarioId, texto);
        return filas.stream().map(RepositorioComerciosJpa::aDominio).toList();
    }

    /** Busca un comercio del usuario; vacío si no existe o pertenece a otro. */
    @Override
    public Optional<Comercio> buscar(UUID usuarioId, UUID comercioId) {
        return comercios.findByIdAndUsuarioRef(comercioId, usuarioId).map(RepositorioComerciosJpa::aDominio);
    }

    /** Busca por nombre sin distinguir mayúsculas ni espacios sobrantes. */
    @Override
    public Optional<Comercio> buscarPorNombre(UUID usuarioId, String nombre) {
        return comercios.buscarPorNombre(usuarioId, nombre.strip()).map(RepositorioComerciosJpa::aDominio);
    }

    /**
     * Guarda un comercio nuevo.
     *
     * @throws ConflictoDeComercio si el usuario ya tiene un comercio con ese nombre
     */
    @Override
    public Comercio guardar(UUID usuarioId, Comercio comercio) {
        try {
            return aDominio(comercios.save(aEntidad(usuarioId, comercio, null)));
        } catch (DataIntegrityViolationException error) {
            throw traducir(error);
        }
    }

    /**
     * Guarda el cambio de categoría con control de versión.
     *
     * <p>Delimita su propia transacción: no debe invocarse dentro de otra, porque los errores
     * de confirmación quedarían fuera de la traducción.</p>
     *
     * @throws ComercioNoEncontrado si no existe o no es del usuario
     * @throws ConflictoDeComercio  si la versión está desactualizada
     */
    @Override
    @Transactional
    public Comercio actualizar(UUID usuarioId, Comercio comercio) {
        if (!comercios.existsByIdAndUsuarioRef(comercio.id(), usuarioId)) {
            throw new ComercioNoEncontrado();
        }
        try {
            return aDominio(comercios.saveAndFlush(aEntidad(usuarioId, comercio, comercio.version())));
        } catch (OptimisticLockingFailureException error) {
            throw ConflictoDeComercio.versionDesactualizada(error);
        }
    }

    /** Traduce la violación del nombre único; cualquier otra se devuelve sin cambios. */
    private static RuntimeException traducir(DataIntegrityViolationException error) {
        String causa = String.valueOf(error.getMostSpecificCause().getMessage());
        if (causa.contains(RESTRICCION_NOMBRE)) {
            return ConflictoDeComercio.nombreRepetido(error);
        }
        return error;
    }

    private static Comercio aDominio(ComercioEntidad fila) {
        return new Comercio(fila.id(), fila.nombre(), fila.categoriaId(), fila.version());
    }

    private static ComercioEntidad aEntidad(UUID usuarioId, Comercio comercio, Long version) {
        return new ComercioEntidad(comercio.id(), usuarioId, comercio.nombre(), comercio.categoriaId(), version);
    }
}
