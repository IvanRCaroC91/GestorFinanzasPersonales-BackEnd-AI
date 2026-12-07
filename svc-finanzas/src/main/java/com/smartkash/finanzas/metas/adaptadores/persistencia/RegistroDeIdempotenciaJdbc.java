package com.smartkash.finanzas.metas.adaptadores.persistencia;

import com.smartkash.finanzas.metas.dominio.EstadoDeMeta;
import com.smartkash.finanzas.metas.dominio.SituacionDeMeta;
import com.smartkash.finanzas.metas.puertos.RegistroDeIdempotencia;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

/**
 * Guarda las claves de idempotencia de los aportes en la tabla {@code idempotencia}.
 *
 * <p>La respuesta se guarda como JSON con {@code jsonb_build_object} y se lee campo a campo con
 * el operador {@code ->>}. PostgreSQL conserva los decimales de los números, así que la
 * respuesta repetida es idéntica a la original.</p>
 */
@Repository
class RegistroDeIdempotenciaJdbc implements RegistroDeIdempotencia {

    /** La única operación protegida responde 201 al crear el aporte. */
    private static final int CODIGO_CREADO = 201;

    private static final String BUSCAR = """
            SELECT hash_solicitud,
                   cuerpo_respuesta->>'id' AS id,
                   cuerpo_respuesta->>'nombre' AS nombre,
                   cuerpo_respuesta->>'objetivo' AS objetivo,
                   cuerpo_respuesta->>'fechaObjetivo' AS fecha_objetivo,
                   cuerpo_respuesta->>'aportado' AS aportado,
                   cuerpo_respuesta->>'progreso' AS progreso,
                   cuerpo_respuesta->>'aporteMensualRequerido' AS aporte_mensual_requerido,
                   cuerpo_respuesta->>'estado' AS estado
            FROM idempotencia
            WHERE ambito = :ambito AND clave = :clave
            """;

    private static final String GUARDAR = """
            INSERT INTO idempotencia (ambito, clave, usuario_ref, hash_solicitud, codigo_respuesta, cuerpo_respuesta)
            VALUES (:ambito, :clave, :usuario, :huella, :codigo, jsonb_build_object(
                'id', CAST(:id AS text),
                'nombre', CAST(:nombre AS text),
                'objetivo', CAST(:objetivo AS numeric),
                'fechaObjetivo', CAST(:fechaObjetivo AS date),
                'aportado', CAST(:aportado AS numeric),
                'progreso', CAST(:progreso AS numeric),
                'aporteMensualRequerido', CAST(:aporteMensualRequerido AS numeric),
                'estado', CAST(:estado AS text)))
            """;

    private final NamedParameterJdbcTemplate jdbc;

    RegistroDeIdempotenciaJdbc(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public Optional<RespuestaGuardada> buscar(String ambito, String clave) {
        MapSqlParameterSource parametros = new MapSqlParameterSource()
                .addValue("ambito", ambito)
                .addValue("clave", clave);
        return jdbc.query(BUSCAR, parametros, (fila, numero) -> new RespuestaGuardada(
                fila.getString("hash_solicitud"),
                new SituacionDeMeta(UUID.fromString(fila.getString("id")), fila.getString("nombre"),
                        new BigDecimal(fila.getString("objetivo")), LocalDate.parse(fila.getString("fecha_objetivo")),
                        new BigDecimal(fila.getString("aportado")), new BigDecimal(fila.getString("progreso")),
                        new BigDecimal(fila.getString("aporte_mensual_requerido")),
                        EstadoDeMeta.valueOf(fila.getString("estado"))))).stream().findFirst();
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void guardar(String ambito, String clave, UUID usuarioId, String huella, SituacionDeMeta respuesta) {
        jdbc.update(GUARDAR, new MapSqlParameterSource()
                .addValue("ambito", ambito)
                .addValue("clave", clave)
                .addValue("usuario", usuarioId)
                .addValue("huella", huella)
                .addValue("codigo", CODIGO_CREADO)
                .addValue("id", respuesta.id().toString())
                .addValue("nombre", respuesta.nombre())
                .addValue("objetivo", respuesta.objetivo())
                .addValue("fechaObjetivo", respuesta.fechaObjetivo())
                .addValue("aportado", respuesta.aportado())
                .addValue("progreso", respuesta.progreso())
                .addValue("aporteMensualRequerido", respuesta.aporteMensualRequerido())
                .addValue("estado", respuesta.estado().name()));
    }
}
