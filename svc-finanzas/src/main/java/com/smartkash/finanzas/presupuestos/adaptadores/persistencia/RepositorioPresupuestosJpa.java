package com.smartkash.finanzas.presupuestos.adaptadores.persistencia;

import com.smartkash.finanzas.presupuestos.dominio.ConflictoDePresupuesto;
import com.smartkash.finanzas.presupuestos.dominio.Presupuesto;
import com.smartkash.finanzas.presupuestos.dominio.PresupuestoNoEncontrado;
import com.smartkash.finanzas.presupuestos.puertos.RepositorioPresupuestos;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Adaptador de persistencia que implementa el puerto {@link RepositorioPresupuestos} con JPA.
 * Convierte entre {@code PresupuestoEntidad} y {@code Presupuesto}, filtra siempre por
 * propietario y traduce los errores de la base de datos a excepciones del dominio.
 */
@Repository
class RepositorioPresupuestosJpa implements RepositorioPresupuestos {

    /** Restricción única de categoría y mes por usuario. */
    private static final String RESTRICCION_DUPLICADO = "uq_presupuestos_categoria_mes";

    private final PresupuestosSpringData presupuestos;

    RepositorioPresupuestosJpa(PresupuestosSpringData presupuestos) {
        this.presupuestos = presupuestos;
    }

    /** Lista los presupuestos del usuario en un mes. */
    @Override
    public List<Presupuesto> listar(UUID usuarioId, YearMonth mes) {
        return presupuestos.findByUsuarioRefAndMes(usuarioId, aFecha(mes)).stream()
                .map(RepositorioPresupuestosJpa::aDominio)
                .toList();
    }

    /** Busca un presupuesto del usuario; vacío si no existe o pertenece a otro. */
    @Override
    public Optional<Presupuesto> buscar(UUID usuarioId, UUID presupuestoId) {
        return presupuestos.findByIdAndUsuarioRef(presupuestoId, usuarioId)
                .map(RepositorioPresupuestosJpa::aDominio);
    }

    /** Indica si ya existe presupuesto para el usuario, la categoría y el mes. */
    @Override
    public boolean existe(UUID usuarioId, UUID categoriaId, YearMonth mes) {
        return presupuestos.existsByUsuarioRefAndCategoriaIdAndMes(usuarioId, categoriaId, aFecha(mes));
    }

    /**
     * Guarda un presupuesto nuevo.
     *
     * @throws ConflictoDePresupuesto si ya existe uno para esa categoría y ese mes
     */
    @Override
    public Presupuesto guardar(UUID usuarioId, Presupuesto presupuesto) {
        try {
            return aDominio(presupuestos.save(aEntidad(usuarioId, presupuesto, null)));
        } catch (DataIntegrityViolationException error) {
            throw traducir(error);
        }
    }

    /**
     * Guarda el cambio de límite con control de versión.
     *
     * <p>Delimita su propia transacción: no debe invocarse dentro de otra, porque los errores
     * de confirmación quedarían fuera de la traducción.</p>
     *
     * @throws PresupuestoNoEncontrado si no existe o no es del usuario
     * @throws ConflictoDePresupuesto  si la versión está desactualizada
     */
    @Override
    @Transactional
    public Presupuesto actualizar(UUID usuarioId, Presupuesto presupuesto) {
        if (!presupuestos.existsByIdAndUsuarioRef(presupuesto.id(), usuarioId)) {
            throw new PresupuestoNoEncontrado();
        }
        try {
            return aDominio(presupuestos.saveAndFlush(aEntidad(usuarioId, presupuesto, presupuesto.version())));
        } catch (OptimisticLockingFailureException error) {
            throw ConflictoDePresupuesto.versionDesactualizada(error);
        }
    }

    /** Elimina el presupuesto del usuario; devuelve si existía. */
    @Override
    @Transactional
    public boolean eliminar(UUID usuarioId, UUID presupuestoId) {
        return presupuestos.deleteByIdAndUsuarioRef(presupuestoId, usuarioId) > 0;
    }

    /** Traduce la violación de la restricción única; cualquier otra se devuelve sin cambios. */
    private static RuntimeException traducir(DataIntegrityViolationException error) {
        String causa = String.valueOf(error.getMostSpecificCause().getMessage());
        if (causa.contains(RESTRICCION_DUPLICADO)) {
            return ConflictoDePresupuesto.duplicado(error);
        }
        return error;
    }

    private static LocalDate aFecha(YearMonth mes) {
        return mes.atDay(1);
    }

    private static Presupuesto aDominio(PresupuestoEntidad fila) {
        return new Presupuesto(fila.id(), fila.categoriaId(), YearMonth.from(fila.mes()),
                fila.limite(), fila.version());
    }

    private static PresupuestoEntidad aEntidad(UUID usuarioId, Presupuesto presupuesto, Long version) {
        return new PresupuestoEntidad(presupuesto.id(), usuarioId, presupuesto.categoriaId(),
                aFecha(presupuesto.mes()), presupuesto.limite(), version);
    }
}
