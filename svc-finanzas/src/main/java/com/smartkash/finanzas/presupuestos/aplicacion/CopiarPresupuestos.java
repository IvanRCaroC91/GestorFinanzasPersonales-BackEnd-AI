package com.smartkash.finanzas.presupuestos.aplicacion;

import com.smartkash.finanzas.presupuestos.dominio.CopiaDePresupuestos;
import com.smartkash.finanzas.presupuestos.dominio.ResultadoCopia;
import com.smartkash.finanzas.presupuestos.puertos.RepositorioPresupuestos;

import java.util.Objects;
import java.util.UUID;

/**
 * Caso de uso: copiar los presupuestos de un mes a otro para no rehacerlos cada mes. Crea los
 * que faltan con el mismo límite y omite, sin sobrescribirlos, los que ya existen.
 */
public class CopiarPresupuestos {

    private final RepositorioPresupuestos presupuestos;

    public CopiarPresupuestos(RepositorioPresupuestos presupuestos) {
        this.presupuestos = Objects.requireNonNull(presupuestos, "El repositorio de presupuestos es obligatorio");
    }

    /** Copia los presupuestos del usuario y devuelve cuántos creó y cuántos omitió. */
    public ResultadoCopia copiar(UUID usuarioId, CopiaDePresupuestos copia) {
        Objects.requireNonNull(usuarioId, "El usuario es obligatorio");
        Objects.requireNonNull(copia, "La copia es obligatoria");
        return presupuestos.copiar(usuarioId, copia);
    }
}
