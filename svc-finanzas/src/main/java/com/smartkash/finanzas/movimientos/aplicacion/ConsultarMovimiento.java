package com.smartkash.finanzas.movimientos.aplicacion;

import com.smartkash.finanzas.movimientos.dominio.Movimiento;
import com.smartkash.finanzas.movimientos.dominio.MovimientoNoEncontrado;
import com.smartkash.finanzas.movimientos.puertos.RepositorioMovimientos;

import java.util.Objects;
import java.util.UUID;

/**
 * Caso de uso: consultar un movimiento con sus líneas.
 */
public class ConsultarMovimiento {

    private final RepositorioMovimientos movimientos;

    public ConsultarMovimiento(RepositorioMovimientos movimientos) {
        this.movimientos = Objects.requireNonNull(movimientos, "El repositorio es obligatorio");
    }

    /**
     * @throws MovimientoNoEncontrado si no existe o es de otro usuario
     */
    public Movimiento consultar(UUID usuarioId, UUID movimientoId) {
        Objects.requireNonNull(usuarioId, "El usuario es obligatorio");
        Objects.requireNonNull(movimientoId, "El movimiento es obligatorio");
        return movimientos.buscar(usuarioId, movimientoId).orElseThrow(MovimientoNoEncontrado::new);
    }
}
