package com.smartkash.finanzas.presupuestos.aplicacion;

import com.smartkash.finanzas.presupuestos.dominio.ConflictoDePresupuesto;
import com.smartkash.finanzas.presupuestos.dominio.Presupuesto;
import com.smartkash.finanzas.presupuestos.dominio.PresupuestoNoEncontrado;
import com.smartkash.finanzas.presupuestos.puertos.RepositorioPresupuestos;

import java.math.BigDecimal;
import java.util.Objects;
import java.util.UUID;

/**
 * Caso de uso: cambiar el límite de un presupuesto.
 */
public class CambiarLimite {

    private final RepositorioPresupuestos presupuestos;

    public CambiarLimite(RepositorioPresupuestos presupuestos) {
        this.presupuestos = Objects.requireNonNull(presupuestos, "El repositorio es obligatorio");
    }

    /**
     * @param version la que el cliente recibió al leer el presupuesto
     * @throws PresupuestoNoEncontrado si no existe o es de otro usuario
     * @throws ConflictoDePresupuesto  si la versión está desactualizada
     */
    public Presupuesto cambiar(UUID usuarioId, UUID presupuestoId, BigDecimal limite, long version) {
        Objects.requireNonNull(usuarioId, "El usuario es obligatorio");
        Objects.requireNonNull(presupuestoId, "El presupuesto es obligatorio");

        Presupuesto actual = presupuestos.buscar(usuarioId, presupuestoId)
                .orElseThrow(PresupuestoNoEncontrado::new);
        if (actual.version() != version) {
            throw ConflictoDePresupuesto.versionDesactualizada();
        }
        Presupuesto cambiado = actual.conLimite(limite);
        if (cambiado.equals(actual)) {
            return actual;
        }
        return presupuestos.actualizar(usuarioId, cambiado);
    }
}