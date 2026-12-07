package com.smartkash.finanzas.movimientos.aplicacion;

import com.smartkash.finanzas.movimientos.dominio.ConflictoDeMovimiento;
import com.smartkash.finanzas.movimientos.dominio.Movimiento;
import com.smartkash.finanzas.movimientos.dominio.MovimientoNoEncontrado;
import com.smartkash.finanzas.movimientos.puertos.RepositorioMovimientos;

import java.util.Objects;
import java.util.UUID;

/**
 * Caso de uso: anular un movimiento con un motivo. El anulado deja de contar en todos los
 * totales y se conserva, con sus datos y su motivo, en el historial.
 */
public class AnularMovimiento {

    private final RepositorioMovimientos movimientos;

    public AnularMovimiento(RepositorioMovimientos movimientos) {
        this.movimientos = Objects.requireNonNull(movimientos, "El repositorio es obligatorio");
    }

    /**
     * @return el movimiento anulado, con la versión nueva
     * @throws MovimientoNoEncontrado   si no existe o es de otro usuario
     * @throws ConflictoDeMovimiento    si ya estaba anulado o otra petición lo cambió a la vez
     * @throws IllegalArgumentException si el motivo está vacío o supera los 200 caracteres
     */
    public Movimiento anular(UUID usuarioId, UUID movimientoId, String motivo) {
        Objects.requireNonNull(usuarioId, "El usuario es obligatorio");
        Objects.requireNonNull(movimientoId, "El movimiento es obligatorio");
        Movimiento actual = movimientos.buscar(usuarioId, movimientoId).orElseThrow(MovimientoNoEncontrado::new);
        return movimientos.actualizar(usuarioId, actual.anulado(motivo));
    }
}
