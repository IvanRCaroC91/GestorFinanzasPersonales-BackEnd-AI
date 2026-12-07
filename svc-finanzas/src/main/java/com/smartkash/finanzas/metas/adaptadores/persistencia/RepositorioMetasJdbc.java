package com.smartkash.finanzas.metas.adaptadores.persistencia;

import com.smartkash.finanzas.metas.dominio.Aporte;
import com.smartkash.finanzas.metas.dominio.EstadoDeMeta;
import com.smartkash.finanzas.metas.dominio.Meta;
import com.smartkash.finanzas.metas.puertos.RepositorioMetas;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Implementa el almacén de metas con SQL sobre las tablas {@code metas} y {@code aportes_meta}.
 *
 * <p>Lo aportado no se guarda en la meta: se calcula sumando los aportes y restando los retiros.
 * Así no hay un total que pueda desincronizarse de su detalle.</p>
 */
@Repository
class RepositorioMetasJdbc implements RepositorioMetas {

    private static final String APORTADO = "COALESCE(SUM(CASE a.tipo WHEN 'APORTE' THEN a.importe ELSE -a.importe END), 0)";

    private static final String LISTAR = """
            SELECT m.id, m.nombre, m.objetivo, m.fecha_objetivo, m.estado, %s AS aportado
            FROM metas m
            LEFT JOIN aportes_meta a ON a.meta_id = m.id
            WHERE m.usuario_ref = :usuario
            GROUP BY m.id
            ORDER BY m.fecha_objetivo, m.nombre, m.id
            """.formatted(APORTADO);

    private static final String BLOQUEAR = """
            SELECT id, nombre, objetivo, fecha_objetivo, estado
            FROM metas
            WHERE id = :id AND usuario_ref = :usuario
            FOR UPDATE
            """;

    private static final String APORTADO_DE_LA_META = """
            SELECT %s FROM aportes_meta a WHERE a.meta_id = :id
            """.formatted(APORTADO);

    private final NamedParameterJdbcTemplate jdbc;

    RepositorioMetasJdbc(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    @Transactional(readOnly = true)
    public List<Meta> listar(UUID usuarioId) {
        return jdbc.query(LISTAR, new MapSqlParameterSource("usuario", usuarioId),
                (fila, numero) -> meta(fila, fila.getBigDecimal("aportado")));
    }

    @Override
    @Transactional
    public void crear(UUID usuarioId, Meta meta, EstadoDeMeta estado) {
        jdbc.update("""
                INSERT INTO metas (id, usuario_ref, nombre, objetivo, fecha_objetivo, estado)
                VALUES (:id, :usuario, :nombre, :objetivo, :fechaObjetivo, :estado)
                """, new MapSqlParameterSource()
                .addValue("id", meta.id())
                .addValue("usuario", usuarioId)
                .addValue("nombre", meta.nombre())
                .addValue("objetivo", meta.objetivo())
                .addValue("fechaObjetivo", meta.fechaObjetivo())
                .addValue("estado", estado.name()));
    }

    /*
     * Son dos sentencias a propósito. Con el nivel de aislamiento por defecto de PostgreSQL,
     * cada sentencia ve lo confirmado al empezar. La primera puede quedar esperando el bloqueo
     * mientras otra transacción registra un retiro; si la suma fuera parte de esa misma
     * sentencia, vería lo aportado de antes de ese retiro. La segunda empieza después de obtener
     * el bloqueo y ve el total real.
     */
    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public Optional<Meta> bloquear(UUID usuarioId, UUID metaId) {
        MapSqlParameterSource parametros = new MapSqlParameterSource()
                .addValue("id", metaId)
                .addValue("usuario", usuarioId);
        List<Meta> sinAportado = jdbc.query(BLOQUEAR, parametros, (fila, numero) -> meta(fila, BigDecimal.ZERO));
        if (sinAportado.isEmpty()) {
            return Optional.empty();
        }
        BigDecimal aportado = jdbc.queryForObject(APORTADO_DE_LA_META, parametros, BigDecimal.class);
        Meta meta = sinAportado.getFirst();
        return Optional.of(new Meta(meta.id(), meta.nombre(), meta.objetivo(), meta.fechaObjetivo(), aportado,
                meta.cancelada()));
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void registrarAporte(UUID usuarioId, UUID metaId, Aporte aporte, EstadoDeMeta estado) {
        MapSqlParameterSource parametros = new MapSqlParameterSource()
                .addValue("id", UUID.randomUUID())
                .addValue("meta", metaId)
                .addValue("usuario", usuarioId)
                .addValue("tipo", aporte.tipo().name())
                .addValue("importe", aporte.importe())
                .addValue("fecha", aporte.fecha())
                .addValue("estado", estado.name());
        jdbc.update("""
                INSERT INTO aportes_meta (id, meta_id, usuario_ref, tipo, importe, fecha)
                VALUES (:id, :meta, :usuario, :tipo, :importe, :fecha)
                """, parametros);
        jdbc.update("UPDATE metas SET estado = :estado WHERE id = :meta AND usuario_ref = :usuario", parametros);
    }

    private static Meta meta(ResultSet fila, BigDecimal aportado) throws SQLException {
        return new Meta(fila.getObject("id", UUID.class), fila.getString("nombre"), fila.getBigDecimal("objetivo"),
                fila.getObject("fecha_objetivo", LocalDate.class), aportado,
                EstadoDeMeta.CANCELADA.name().equals(fila.getString("estado")));
    }
}
