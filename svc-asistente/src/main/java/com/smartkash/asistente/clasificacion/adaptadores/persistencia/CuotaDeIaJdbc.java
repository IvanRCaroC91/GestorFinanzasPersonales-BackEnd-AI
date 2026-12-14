package com.smartkash.asistente.clasificacion.adaptadores.persistencia;

import com.smartkash.asistente.clasificacion.puertos.CuotaDeIa;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

/**
 * Cuota diaria de IA guardada en la tabla {@code uso_diario}, una fila por usuario, fecha y función.
 *
 * <p>La reserva es una sola sentencia atómica: crea el contador o lo incrementa sin superar el
 * límite, devolviendo cuántas unidades se concedieron mediante {@code RETURNING old, new} de
 * PostgreSQL 18. El bloqueo de fila de {@code ON CONFLICT DO UPDATE} garantiza que peticiones
 * simultáneas nunca excedan el límite.</p>
 */
@Repository
class CuotaDeIaJdbc implements CuotaDeIa {

    private static final String RESERVAR = """
            INSERT INTO uso_diario AS uso (usuario_ref, fecha, funcion, solicitudes)
            VALUES (:usuario, :fecha, :funcion, LEAST(:solicitadas, :limite))
            ON CONFLICT ON CONSTRAINT pk_uso_diario DO UPDATE
                SET solicitudes = LEAST(uso.solicitudes + :solicitadas, :limite)
                WHERE uso.solicitudes < :limite
            RETURNING new.solicitudes - coalesce(old.solicitudes, 0) AS concedidas
            """;

    private final NamedParameterJdbcTemplate jdbc;

    CuotaDeIaJdbc(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * {@inheritDoc}
     *
     * <p>No abre transacción adicional: la sentencia se confirma sola antes de llamar al proveedor.</p>
     */
    @Override
    public int reservar(UUID usuarioId, LocalDate fecha, String funcion, int solicitadas, int limite) {
        Objects.requireNonNull(usuarioId, "El usuario es obligatorio");
        Objects.requireNonNull(fecha, "La fecha es obligatoria");
        Objects.requireNonNull(funcion, "La función es obligatoria");
        if (funcion.isBlank()) {
            throw new IllegalArgumentException("La función no puede estar vacía");
        }
        if (solicitadas < 1) {
            throw new IllegalArgumentException("Hay que reservar al menos una solicitud");
        }
        if (limite < 0) {
            throw new IllegalArgumentException("El límite no puede ser negativo");
        }
        MapSqlParameterSource parametros = new MapSqlParameterSource()
                .addValue("usuario", usuarioId)
                .addValue("fecha", fecha)
                .addValue("funcion", funcion)
                .addValue("solicitadas", solicitadas)
                .addValue("limite", limite);
        return jdbc.query(RESERVAR, parametros, (fila, numero) -> fila.getInt("concedidas"))
                .stream().findFirst().orElse(0);
    }
}
