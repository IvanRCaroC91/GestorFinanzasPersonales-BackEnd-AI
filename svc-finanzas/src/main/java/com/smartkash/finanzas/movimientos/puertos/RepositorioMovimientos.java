package com.smartkash.finanzas.movimientos.puertos;

import com.smartkash.finanzas.movimientos.dominio.Movimiento;

import java.time.YearMonth;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Puerto de salida para guardar y consultar movimientos con sus líneas. Todas las operaciones
 * se limitan al propietario indicado.
 */
public interface RepositorioMovimientos {

    /** Guarda un movimiento nuevo junto con sus líneas, en una sola operación. */
    Movimiento guardar(UUID usuarioId, Movimiento movimiento);

    /** Busca un movimiento del usuario; vacío si no existe o es de otro. */
    Optional<Movimiento> buscar(UUID usuarioId, UUID movimientoId);

    /** Busca los movimientos del usuario que cumplen el filtro, del más reciente al más antiguo. */
    PaginaDeMovimientos buscar(UUID usuarioId, FiltroDeMovimientos filtro, int pagina, int tamano);

    /**
     * Elimina un movimiento del usuario con sus líneas.
     *
     * @return {@code true} si existía y se eliminó
     */
    boolean eliminar(UUID usuarioId, UUID movimientoId);

    /**
     * Suma por comercio los gastos efectivos del usuario con fecha dentro del mes.
     *
     * @return el total y el número de compras de cada comercio con alguna compra en el mes
     */
    Map<UUID, TotalDelMes> totalesPorComercio(UUID usuarioId, YearMonth mes);
}
