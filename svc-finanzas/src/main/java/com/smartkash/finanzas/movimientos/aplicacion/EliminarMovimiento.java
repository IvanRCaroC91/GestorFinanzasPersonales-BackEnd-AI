package com.smartkash.finanzas.movimientos.aplicacion;

import com.smartkash.finanzas.movimientos.dominio.MovimientoNoEncontrado;
import com.smartkash.finanzas.movimientos.puertos.RepositorioMovimientos;

import java.util.Objects;
import java.util.UUID;

/**
 * Caso de uso: eliminar un movimiento manual con sus líneas.
 */
public class EliminarMovimiento {

    private final RepositorioMovimientos movimientos;

    public EliminarMovimiento(RepositorioMovimientos movimientos) {
        this.movimientos = Objects.requireNonNull(movimientos, "El repositorio es obligatorio");
    }

    /**
     * @throws MovimientoNoEncontrado si no existe o es de otro usuario
     */
    public void eliminar(UUID usuarioId, UUID movimientoId) {
        Objects.requireNonNull(usuarioId, "El usuario es obligatorio");
        Objects.requireNonNull(movimientoId, "El movimiento es obligatorio");
        if (!movimientos.eliminar(usuarioId, movimientoId)) {
            throw new MovimientoNoEncontrado();
        }
    }
}
