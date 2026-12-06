package com.smartkash.finanzas.presupuestos.aplicacion;

import com.smartkash.finanzas.presupuestos.dominio.PresupuestoNoEncontrado;
import com.smartkash.finanzas.presupuestos.puertos.RepositorioPresupuestos;

import java.util.Objects;
import java.util.UUID;

/**
 * Caso de uso: eliminar un presupuesto.
 */
public class EliminarPresupuesto {

    private final RepositorioPresupuestos presupuestos;

    public EliminarPresupuesto(RepositorioPresupuestos presupuestos) {
        this.presupuestos = Objects.requireNonNull(presupuestos, "El repositorio es obligatorio");
    }

    /**
     * @throws PresupuestoNoEncontrado si no existe o es de otro usuario
     */
    public void eliminar(UUID usuarioId, UUID presupuestoId) {
        Objects.requireNonNull(usuarioId, "El usuario es obligatorio");
        Objects.requireNonNull(presupuestoId, "El presupuesto es obligatorio");
        if (!presupuestos.eliminar(usuarioId, presupuestoId)) {
            throw new PresupuestoNoEncontrado();
        }
    }
}