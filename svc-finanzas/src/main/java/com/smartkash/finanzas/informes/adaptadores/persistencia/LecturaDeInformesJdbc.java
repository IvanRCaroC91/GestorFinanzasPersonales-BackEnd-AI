package com.smartkash.finanzas.informes.adaptadores.persistencia;

import com.smartkash.finanzas.informes.dominio.CifrasDelMes;
import com.smartkash.finanzas.informes.dominio.EjecucionDeCategoria;
import com.smartkash.finanzas.informes.dominio.EjecucionDelMes;
import com.smartkash.finanzas.informes.dominio.GastoDeCategoria;
import com.smartkash.finanzas.informes.dominio.LineaDeCategoria;
import com.smartkash.finanzas.informes.dominio.MesDeEvolucion;
import com.smartkash.finanzas.informes.puertos.LecturaDeInformes;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Implementación del puerto de informes con SQL agregado sobre PostgreSQL.
 *
 * <p>Cada lectura es una sola sentencia: la base suma y agrupa, y Java solo recibe una fila por
 * categoría o por línea. Los valores siempre viajan como parámetros. El mes se filtra por rango
 * de fechas ({@code fecha >= inicio AND fecha < fin}) para aprovechar los índices.</p>
 */
@Repository
class LecturaDeInformesJdbc implements LecturaDeInformes {

    /** Suma por categoría de las líneas de los gastos efectivos del mes. */
    private static final String GASTO_DEL_MES = """
            SELECT l.categoria_id, SUM(l.valor_total) AS total, COUNT(DISTINCT m.id) AS movimientos
            FROM lineas_movimiento l
            JOIN movimientos m ON m.id = l.movimiento_id
            WHERE l.usuario_ref = :usuario AND m.usuario_ref = :usuario
              AND m.tipo = 'GASTO' AND m.estado = 'EFECTIVO'
              AND m.fecha >= :inicio AND m.fecha < :fin
            GROUP BY l.categoria_id
            """;

    /*
     * Las filas de los presupuestos y la del gasto no presupuestado salen de la misma sentencia,
     * así se leen en el mismo instante y los totales no pueden contradecirse. La última fila,
     * sin categoría, es el gasto no presupuestado.
     */
    private static final String EJECUCION = "WITH gasto AS (" + GASTO_DEL_MES + """
            ), plan AS (
                SELECT p.categoria_id, p.limite
                FROM presupuestos p
                WHERE p.usuario_ref = :usuario AND p.mes = :inicio
            )
            SELECT c.id AS categoria_id, c.nombre, plan.limite, COALESCE(g.total, 0) AS ejecutado
            FROM plan
            JOIN categorias c ON c.id = plan.categoria_id AND c.usuario_ref = :usuario
            LEFT JOIN gasto g ON g.categoria_id = plan.categoria_id
            UNION ALL
            SELECT NULL, NULL, NULL, COALESCE(SUM(g.total), 0)
            FROM gasto g
            WHERE g.categoria_id NOT IN (SELECT categoria_id FROM plan)
            """;

    private static final String DISTRIBUCION = "WITH gasto AS (" + GASTO_DEL_MES + """
            )
            SELECT c.id, c.nombre, c.color, c.icono, COALESCE(g.total, 0) AS total,
                   COALESCE(g.movimientos, 0) AS movimientos, p.limite
            FROM categorias c
            LEFT JOIN gasto g ON g.categoria_id = c.id
            LEFT JOIN presupuestos p
                   ON p.usuario_ref = c.usuario_ref AND p.categoria_id = c.id AND p.mes = :inicio
            WHERE c.usuario_ref = :usuario AND c.tipo = 'GASTO'
              AND (CAST(:incluirVacias AS boolean) OR g.total IS NOT NULL)
            """;

    private static final String LINEAS_DE_CATEGORIA = """
            SELECT m.id AS movimiento_id, m.fecha, co.nombre AS comercio, l.descripcion, l.cantidad, l.valor_total
            FROM lineas_movimiento l
            JOIN movimientos m ON m.id = l.movimiento_id
            LEFT JOIN comercios co ON co.id = m.comercio_id
            WHERE l.usuario_ref = :usuario AND m.usuario_ref = :usuario AND l.categoria_id = :categoria
              AND m.tipo = 'GASTO' AND m.estado = 'EFECTIVO'
              AND m.fecha >= :inicio AND m.fecha < :fin
            ORDER BY m.fecha DESC, m.creado_en DESC, m.id, l.numero
            """;

    /*
     * Ingresos por su importe y gastos desde sus líneas, con el número de movimientos efectivos
     * de cada tipo. Los movimientos no llevan cuenta, así que el saldo calculado de una cuenta es
     * su saldo inicial: se suman las cuentas activas.
     */
    private static final String RESUMEN = """
            WITH ingresos AS (
                SELECT COALESCE(SUM(m.importe), 0) AS total, COUNT(*) AS registros
                FROM movimientos m
                WHERE m.usuario_ref = :usuario AND m.tipo = 'INGRESO' AND m.estado = 'EFECTIVO'
                  AND m.fecha >= :inicio AND m.fecha < :fin
            ), gastos AS (
                SELECT COALESCE(SUM(l.valor_total), 0) AS total, COUNT(DISTINCT m.id) AS registros
                FROM lineas_movimiento l
                JOIN movimientos m ON m.id = l.movimiento_id
                WHERE l.usuario_ref = :usuario AND m.usuario_ref = :usuario
                  AND m.tipo = 'GASTO' AND m.estado = 'EFECTIVO'
                  AND m.fecha >= :inicio AND m.fecha < :fin
            ), saldo AS (
                SELECT COALESCE(SUM(c.saldo_inicial), 0) AS total
                FROM cuentas c
                WHERE c.usuario_ref = :usuario AND NOT c.archivada
            )
            SELECT i.total AS ingresos, g.total AS gastos, i.registros + g.registros AS registros,
                   s.total AS saldo
            FROM ingresos i CROSS JOIN gastos g CROSS JOIN saldo s
            """;

    /*
     * generate_series produce un mes por fila, también los meses sin movimientos; los totales se
     * agrupan por el primer día de cada mes y se unen a esa serie.
     */
    private static final String EVOLUCION = """
            WITH serie AS (
                SELECT CAST(generate_series(CAST(:desde AS date), CAST(:hasta AS date), INTERVAL '1 month') AS date)
                       AS mes
            ), ingresos AS (
                SELECT CAST(date_trunc('month', m.fecha) AS date) AS mes, SUM(m.importe) AS total
                FROM movimientos m
                WHERE m.usuario_ref = :usuario AND m.tipo = 'INGRESO' AND m.estado = 'EFECTIVO'
                  AND m.fecha >= :desde AND m.fecha < :fin
                GROUP BY 1
            ), gastos AS (
                SELECT CAST(date_trunc('month', m.fecha) AS date) AS mes, SUM(l.valor_total) AS total
                FROM lineas_movimiento l
                JOIN movimientos m ON m.id = l.movimiento_id
                WHERE l.usuario_ref = :usuario AND m.usuario_ref = :usuario
                  AND m.tipo = 'GASTO' AND m.estado = 'EFECTIVO'
                  AND m.fecha >= :desde AND m.fecha < :fin
                GROUP BY 1
            )
            SELECT s.mes, COALESCE(i.total, 0) AS ingresos, COALESCE(g.total, 0) AS gastos,
                   (i.mes IS NULL AND g.mes IS NULL) AS sin_registros
            FROM serie s
            LEFT JOIN ingresos i ON i.mes = s.mes
            LEFT JOIN gastos g ON g.mes = s.mes
            ORDER BY s.mes
            """;

    private final NamedParameterJdbcTemplate jdbc;

    LecturaDeInformesJdbc(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public EjecucionDelMes ejecucionDelMes(UUID usuarioId, YearMonth mes) {
        List<EjecucionDeCategoria> categorias = new ArrayList<>();
        BigDecimal[] noPresupuestado = {BigDecimal.ZERO};
        jdbc.query(EJECUCION, parametros(usuarioId, mes), fila -> {
            UUID categoriaId = fila.getObject("categoria_id", UUID.class);
            if (categoriaId == null) {
                noPresupuestado[0] = fila.getBigDecimal("ejecutado");
            } else {
                categorias.add(new EjecucionDeCategoria(categoriaId, fila.getString("nombre"),
                        fila.getBigDecimal("limite"), fila.getBigDecimal("ejecutado")));
            }
        });
        return new EjecucionDelMes(mes, categorias, noPresupuestado[0]);
    }

    @Override
    public List<GastoDeCategoria> gastoPorCategoria(UUID usuarioId, YearMonth mes, boolean incluirVacias) {
        return jdbc.query(DISTRIBUCION, parametros(usuarioId, mes).addValue("incluirVacias", incluirVacias),
                (fila, numero) -> new GastoDeCategoria(fila.getObject("id", UUID.class), fila.getString("nombre"),
                        fila.getString("color"), fila.getString("icono"), fila.getBigDecimal("total"),
                        fila.getLong("movimientos"), fila.getBigDecimal("limite")));
    }

    @Override
    public List<LineaDeCategoria> lineasDeCategoria(UUID usuarioId, UUID categoriaId, YearMonth mes) {
        return jdbc.query(LINEAS_DE_CATEGORIA, parametros(usuarioId, mes).addValue("categoria", categoriaId),
                (fila, numero) -> new LineaDeCategoria(fila.getObject("movimiento_id", UUID.class),
                        fila.getObject("fecha", LocalDate.class), fila.getString("comercio"),
                        fila.getString("descripcion"), fila.getBigDecimal("cantidad"),
                        fila.getBigDecimal("valor_total")));
    }

    @Override
    public CifrasDelMes cifrasDelMes(UUID usuarioId, YearMonth mes) {
        return jdbc.queryForObject(RESUMEN, parametros(usuarioId, mes),
                (fila, numero) -> new CifrasDelMes(mes, fila.getBigDecimal("ingresos"), fila.getBigDecimal("gastos"),
                        fila.getLong("registros"), fila.getBigDecimal("saldo")));
    }

    @Override
    public List<MesDeEvolucion> evolucion(UUID usuarioId, YearMonth desde, YearMonth hasta) {
        MapSqlParameterSource parametros = new MapSqlParameterSource()
                .addValue("usuario", usuarioId)
                .addValue("desde", desde.atDay(1))
                .addValue("hasta", hasta.atDay(1))
                .addValue("fin", hasta.plusMonths(1).atDay(1));
        return jdbc.query(EVOLUCION, parametros,
                (fila, numero) -> new MesDeEvolucion(YearMonth.from(fila.getObject("mes", LocalDate.class)),
                        fila.getBigDecimal("ingresos"), fila.getBigDecimal("gastos"),
                        fila.getBoolean("sin_registros")));
    }

    private static MapSqlParameterSource parametros(UUID usuarioId, YearMonth mes) {
        return new MapSqlParameterSource()
                .addValue("usuario", usuarioId)
                .addValue("inicio", mes.atDay(1))
                .addValue("fin", mes.plusMonths(1).atDay(1));
    }
}
