package com.smartkash.finanzas.movimientos.adaptadores.persistencia;

import com.smartkash.finanzas.movimientos.dominio.ConflictoDeMovimiento;
import com.smartkash.finanzas.movimientos.dominio.EstadoDeMovimiento;
import com.smartkash.finanzas.movimientos.dominio.LineaDeGasto;
import com.smartkash.finanzas.movimientos.dominio.Movimiento;
import com.smartkash.finanzas.movimientos.dominio.MovimientoNoEncontrado;
import com.smartkash.finanzas.movimientos.dominio.OrigenDeMovimiento;
import com.smartkash.finanzas.movimientos.dominio.TipoDeMovimiento;
import com.smartkash.finanzas.movimientos.puertos.FiltroDeMovimientos;
import com.smartkash.finanzas.movimientos.puertos.PaginaDeMovimientos;
import com.smartkash.finanzas.movimientos.puertos.RepositorioMovimientos;
import com.smartkash.finanzas.movimientos.puertos.TotalDelMes;
import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Adaptador de persistencia que implementa el puerto {@link RepositorioMovimientos} con JPA.
 *
 * <p>La cabecera y las líneas se guardan en la misma transacción. Al leer, las líneas y el
 * nombre del comercio de una página se cargan con una consulta cada uno, no una por
 * movimiento. Todas las consultas filtran por propietario.</p>
 */
@Repository
class RepositorioMovimientosJpa implements RepositorioMovimientos {

    private final EntityManager entityManager;
    private final MovimientosSpringData movimientos;
    private final ComerciosSpringData comercios;

    RepositorioMovimientosJpa(EntityManager entityManager, MovimientosSpringData movimientos,
                              ComerciosSpringData comercios) {
        this.entityManager = entityManager;
        this.movimientos = movimientos;
        this.comercios = comercios;
    }

    /**
     * Inserta la cabecera y sus líneas. El instante de registro se guarda con precisión de
     * microsegundos, la que admite PostgreSQL, y se devuelve tal como quedó guardado.
     */
    @Override
    @Transactional
    public Movimiento guardar(UUID usuarioId, Movimiento movimiento) {
        Instant registro = movimiento.creadoEn().truncatedTo(ChronoUnit.MICROS);
        MovimientoEntidad cabecera = aEntidad(usuarioId, movimiento, registro, registro, null);
        entityManager.persist(cabecera);
        List<LineaMovimientoEntidad> lineas = aEntidades(usuarioId, movimiento);
        lineas.forEach(entityManager::persist);
        entityManager.flush();
        return aDominio(cabecera, lineas, movimiento.comercio());
    }

    /**
     * Guarda primero la cabecera, con control de versión, y después, solo si cambiaron, sustituye
     * las líneas: las borra con una sentencia y vuelve a insertarlas. Borrar antes de insertar
     * evita chocar con la restricción única del número de línea.
     *
     * <p>Delimita su propia transacción: no debe invocarse dentro de otra, porque los errores
     * de confirmación quedarían fuera de la traducción.</p>
     */
    @Override
    @Transactional
    public Movimiento actualizar(UUID usuarioId, Movimiento movimiento) {
        if (!movimientos.existsByIdAndUsuarioRef(movimiento.id(), usuarioId)) {
            throw new MovimientoNoEncontrado();
        }
        MovimientoEntidad cabecera;
        try {
            cabecera = movimientos.saveAndFlush(aEntidad(usuarioId, movimiento,
                    movimiento.creadoEn().truncatedTo(ChronoUnit.MICROS),
                    Instant.now().truncatedTo(ChronoUnit.MICROS), movimiento.version()));
        } catch (OptimisticLockingFailureException error) {
            throw ConflictoDeMovimiento.versionDesactualizada(error);
        }

        List<LineaMovimientoEntidad> guardadas = movimientos.lineasDe(List.of(movimiento.id()));
        if (!guardadas.stream().map(RepositorioMovimientosJpa::aDominio).toList().equals(movimiento.lineas())) {
            movimientos.eliminarLineas(movimiento.id());
            guardadas = aEntidades(usuarioId, movimiento);
            guardadas.forEach(entityManager::persist);
            entityManager.flush();
        }
        return aDominio(cabecera, guardadas, movimiento.comercio());
    }

    /** Busca un movimiento del usuario con sus líneas; vacío si no existe o es de otro. */
    @Override
    @Transactional(readOnly = true)
    public Optional<Movimiento> buscar(UUID usuarioId, UUID movimientoId) {
        return movimientos.findByIdAndUsuarioRef(movimientoId, usuarioId)
                .map(fila -> completar(usuarioId, List.of(fila)).getFirst());
    }

    /**
     * Busca con los criterios del filtro que no son {@code null}. El orden es fecha
     * descendente, después instante de registro descendente y, ante un empate, el
     * identificador, para que las páginas no repitan ni salten filas.
     */
    @Override
    @Transactional(readOnly = true)
    public PaginaDeMovimientos buscar(UUID usuarioId, FiltroDeMovimientos filtro, int pagina, int tamano) {
        StringBuilder condiciones = new StringBuilder(" from MovimientoEntidad m where m.usuarioRef = :usuario");
        Map<String, Object> parametros = new HashMap<>();
        parametros.put("usuario", usuarioId);
        if (filtro.desde() != null) {
            condiciones.append(" and m.fecha >= :desde");
            parametros.put("desde", filtro.desde());
        }
        if (filtro.hasta() != null) {
            condiciones.append(" and m.fecha <= :hasta");
            parametros.put("hasta", filtro.hasta());
        }
        if (filtro.tipo() != null) {
            condiciones.append(" and m.tipo = :tipo");
            parametros.put("tipo", filtro.tipo().name());
        }
        if (filtro.comercioId() != null) {
            condiciones.append(" and m.comercioId = :comercio");
            parametros.put("comercio", filtro.comercioId());
        }
        if (filtro.categoriaId() != null) {
            condiciones.append(" and (m.categoriaId = :categoria or exists (select 1 from LineaMovimientoEntidad l")
                    .append(" where l.movimientoId = m.id and l.categoriaId = :categoria))");
            parametros.put("categoria", filtro.categoriaId());
        }

        TypedQuery<Long> conteo = entityManager.createQuery("select count(m)" + condiciones, Long.class);
        TypedQuery<MovimientoEntidad> consulta = entityManager.createQuery(
                "select m" + condiciones + " order by m.fecha desc, m.creadoEn desc, m.id desc",
                MovimientoEntidad.class);
        parametros.forEach((nombre, valor) -> {
            conteo.setParameter(nombre, valor);
            consulta.setParameter(nombre, valor);
        });
        List<MovimientoEntidad> filas = consulta.setFirstResult(pagina * tamano).setMaxResults(tamano).getResultList();
        return new PaginaDeMovimientos(completar(usuarioId, filas), pagina, tamano, conteo.getSingleResult());
    }

    /** Elimina el movimiento del usuario y, en cascada, sus líneas; devuelve si existía. */
    @Override
    @Transactional
    public boolean eliminar(UUID usuarioId, UUID movimientoId) {
        return movimientos.eliminar(movimientoId, usuarioId) > 0;
    }

    /** Agrupa en la base los gastos efectivos del mes por comercio: una fila por comercio. */
    @Override
    @Transactional(readOnly = true)
    public Map<UUID, TotalDelMes> totalesPorComercio(UUID usuarioId, YearMonth mes) {
        List<Object[]> filas = entityManager.createQuery("""
                        select m.comercioId, sum(m.importe), count(m)
                        from MovimientoEntidad m
                        where m.usuarioRef = :usuario and m.tipo = :tipo and m.estado = :estado
                          and m.fecha >= :inicio and m.fecha < :fin
                        group by m.comercioId""", Object[].class)
                .setParameter("usuario", usuarioId)
                .setParameter("tipo", TipoDeMovimiento.GASTO.name())
                .setParameter("estado", EstadoDeMovimiento.EFECTIVO.name())
                .setParameter("inicio", mes.atDay(1))
                .setParameter("fin", mes.plusMonths(1).atDay(1))
                .getResultList();
        Map<UUID, TotalDelMes> totales = new HashMap<>();
        for (Object[] fila : filas) {
            totales.put((UUID) fila[0], new TotalDelMes((BigDecimal) fila[1], (Long) fila[2]));
        }
        return totales;
    }

    /** Añade a cada cabecera sus líneas y el nombre de su comercio, conservando el orden. */
    private List<Movimiento> completar(UUID usuarioId, List<MovimientoEntidad> filas) {
        if (filas.isEmpty()) {
            return List.of();
        }
        List<UUID> ids = filas.stream().map(MovimientoEntidad::id).toList();
        Map<UUID, List<LineaMovimientoEntidad>> lineas = movimientos.lineasDe(ids).stream()
                .collect(Collectors.groupingBy(LineaMovimientoEntidad::movimientoId, LinkedHashMap::new,
                        Collectors.toList()));
        List<UUID> idsDeComercios = filas.stream().map(MovimientoEntidad::comercioId)
                .filter(Objects::nonNull).distinct().toList();
        Map<UUID, String> nombres = idsDeComercios.isEmpty() ? Map.of()
                : comercios.findByUsuarioRefAndIdIn(usuarioId, idsDeComercios).stream()
                        .collect(Collectors.toMap(ComercioEntidad::id, ComercioEntidad::nombre));
        return filas.stream()
                .map(fila -> aDominio(fila, lineas.getOrDefault(fila.id(), List.of()),
                        fila.comercioId() == null ? null : nombres.get(fila.comercioId())))
                .toList();
    }

    private static MovimientoEntidad aEntidad(UUID usuarioId, Movimiento movimiento, Instant creadoEn,
                                              Instant actualizadoEn, Long version) {
        return new MovimientoEntidad(movimiento.id(), usuarioId, movimiento.tipo().name(),
                movimiento.categoriaId(), movimiento.comercioId(), movimiento.importe(), movimiento.fecha(),
                movimiento.descripcion(), movimiento.notas(), movimiento.estado().name(),
                movimiento.motivoAnulacion(), movimiento.origen().name(), creadoEn, actualizadoEn, version);
    }

    private static List<LineaMovimientoEntidad> aEntidades(UUID usuarioId, Movimiento movimiento) {
        return movimiento.lineas().stream()
                .map(linea -> new LineaMovimientoEntidad(linea.id(), usuarioId, movimiento.id(),
                        (short) linea.numero(), linea.descripcion(), linea.cantidad(), linea.valorTotal(),
                        linea.categoriaId()))
                .toList();
    }

    private static Movimiento aDominio(MovimientoEntidad fila, List<LineaMovimientoEntidad> lineas, String comercio) {
        return new Movimiento(fila.id(), TipoDeMovimiento.valueOf(fila.tipo()), fila.importe(), fila.fecha(),
                fila.categoriaId(), fila.comercioId(), comercio, fila.descripcion(), fila.notas(),
                EstadoDeMovimiento.valueOf(fila.estado()), fila.motivoAnulacion(), OrigenDeMovimiento.valueOf(fila.origen()),
                lineas.stream().map(RepositorioMovimientosJpa::aDominio).toList(), fila.creadoEn(), fila.version());
    }

    private static LineaDeGasto aDominio(LineaMovimientoEntidad fila) {
        return new LineaDeGasto(fila.id(), fila.numero(), fila.descripcion(), fila.cantidad(),
                fila.valorTotal(), fila.categoriaId());
    }
}
