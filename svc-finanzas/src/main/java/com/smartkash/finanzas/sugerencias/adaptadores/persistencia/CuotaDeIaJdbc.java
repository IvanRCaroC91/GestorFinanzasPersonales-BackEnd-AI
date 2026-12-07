package com.smartkash.finanzas.sugerencias.adaptadores.persistencia;

import com.smartkash.finanzas.sugerencias.puertos.CuotaDeIa;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

/**
 * Cuota diaria de IA guardada en la tabla {@code uso_ia}, una fila por usuario y día.
 *
 * <p>La reserva es una sola sentencia: crea el contador o lo incrementa sin pasar del límite, y
 * devuelve el valor anterior y el nuevo con {@code RETURNING old.contador, new.contador}, que
 * PostgreSQL admite desde la versión 18. PostgreSQL bloquea la fila durante el
 * {@code ON CONFLICT DO UPDATE}, así que dos peticiones simultáneas se ejecutan una tras otra y
 * la segunda ve lo que concedió la primera. Si el contador ya está en el límite, la condición
 * {@code WHERE} impide la actualización y la sentencia no devuelve filas: se conceden cero.</p>
 */
@Repository
class CuotaDeIaJdbc implements CuotaDeIa {

    private static final String RESERVAR = """
            INSERT INTO uso_ia AS uso (usuario_ref, dia, contador)
            VALUES (:usuario, :dia, LEAST(:solicitadas, :limite))
            ON CONFLICT ON CONSTRAINT pk_uso_ia DO UPDATE
                SET contador = LEAST(uso.contador + :solicitadas, :limite),
                    actualizado_en = now()
                WHERE uso.contador < :limite
            RETURNING new.contador - coalesce(old.contador, 0) AS concedidas
            """;

    private final NamedParameterJdbcTemplate jdbc;

    CuotaDeIaJdbc(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * {@inheritDoc}
     *
     * <p>No abre transacción: el caso de uso no tiene ninguna, así que la sentencia se confirma
     * sola y la reserva queda hecha antes de llamar al proveedor.</p>
     *
     * @throws IllegalArgumentException si se piden menos de una solicitud o el límite es negativo;
     *         por ser un {@code @Repository}, Spring la entrega envuelta en
     *         {@code InvalidDataAccessApiUsageException}
     */
    @Override
    public int reservar(UUID usuarioId, LocalDate dia, int solicitadas, int limite) {
        Objects.requireNonNull(usuarioId, "El usuario es obligatorio");
        Objects.requireNonNull(dia, "El día es obligatorio");
        if (solicitadas < 1) {
            throw new IllegalArgumentException("Hay que reservar al menos una solicitud");
        }
        if (limite < 0) {
            throw new IllegalArgumentException("El límite no puede ser negativo");
        }
        MapSqlParameterSource parametros = new MapSqlParameterSource()
                .addValue("usuario", usuarioId)
                .addValue("dia", dia)
                .addValue("solicitadas", solicitadas)
                .addValue("limite", limite);
        return jdbc.query(RESERVAR, parametros, (fila, numero) -> fila.getInt("concedidas"))
                .stream().findFirst().orElse(0);
    }
}
