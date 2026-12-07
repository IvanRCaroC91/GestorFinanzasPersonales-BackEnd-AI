package com.smartkash.finanzas.presupuestos.adaptadores.persistencia;

import com.smartkash.finanzas.presupuestos.dominio.ConflictoDePresupuesto;
import com.smartkash.finanzas.presupuestos.dominio.CopiaDePresupuestos;
import com.smartkash.finanzas.presupuestos.dominio.ResultadoCopia;
import com.smartkash.finanzas.presupuestos.dominio.Presupuesto;
import com.smartkash.finanzas.presupuestos.dominio.PresupuestoNoEncontrado;
import com.smartkash.finanzas.presupuestos.puertos.RepositorioPresupuestos;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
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

    /*
     * Una sola sentencia: «origen» lee los presupuestos del mes de origen, «creados» inserta en
     * el destino los que faltan (ON CONFLICT DO NOTHING omite los que ya existen gracias a la
     * restricción única) y el SELECT final cuenta ambos. Al ser una sentencia, el total y los
     * creados salen de la misma foto de los datos, también con copias simultáneas.
     */
    private static final String COPIAR = """
            WITH origen AS (
                SELECT categoria_id, limite
                FROM presupuestos
                WHERE usuario_ref = :usuario AND mes = :origen
            ), creados AS (
                INSERT INTO presupuestos (id, usuario_ref, categoria_id, mes, limite)
                SELECT gen_random_uuid(), :usuario, o.categoria_id, :destino, o.limite
                FROM origen o
                ON CONFLICT ON CONSTRAINT uq_presupuestos_categoria_mes DO NOTHING
                RETURNING 1
            )
            SELECT (SELECT count(*) FROM origen) AS en_origen, (SELECT count(*) FROM creados) AS creados
            """;

    private final PresupuestosSpringData presupuestos;
    private final NamedParameterJdbcTemplate jdbc;

    RepositorioPresupuestosJpa(PresupuestosSpringData presupuestos, NamedParameterJdbcTemplate jdbc) {
        this.presupuestos = presupuestos;
        this.jdbc = jdbc;
    }

    /** Copia los presupuestos que faltan en el mes de destino y cuenta creados y omitidos. */
    @Override
    @Transactional
    public ResultadoCopia copiar(UUID usuarioId, CopiaDePresupuestos copia) {
        MapSqlParameterSource parametros = new MapSqlParameterSource()
                .addValue("usuario", usuarioId)
                .addValue("origen", aFecha(copia.origen()))
                .addValue("destino", aFecha(copia.destino()));
        return jdbc.queryForObject(COPIAR, parametros,
                (fila, numero) -> ResultadoCopia.de(fila.getInt("en_origen"), fila.getInt("creados")));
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
