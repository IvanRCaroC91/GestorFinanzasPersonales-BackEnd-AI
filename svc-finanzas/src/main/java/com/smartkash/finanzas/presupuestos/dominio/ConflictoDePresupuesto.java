package com.smartkash.finanzas.presupuestos.dominio;

import java.util.Objects;

/**
 * Indica que la operación choca con el estado actual de un presupuesto.
 * El {@link Motivo} permite al cliente distinguir el caso sin interpretar el texto.
 */
public class ConflictoDePresupuesto extends RuntimeException {

    public enum Motivo {
        PRESUPUESTO_DUPLICADO,
        VERSION_DESACTUALIZADA
    }

    private final Motivo motivo;

    private ConflictoDePresupuesto(Motivo motivo, String mensaje, Throwable causa) {
        super(mensaje, causa);
        this.motivo = Objects.requireNonNull(motivo, "El motivo es obligatorio");
    }

    public static ConflictoDePresupuesto duplicado() {
        return duplicado(null);
    }

    public static ConflictoDePresupuesto duplicado(Throwable causa) {
        return new ConflictoDePresupuesto(Motivo.PRESUPUESTO_DUPLICADO,
                "Ya tienes un presupuesto para esa categoría y ese mes.", causa);
    }

    public static ConflictoDePresupuesto versionDesactualizada() {
        return versionDesactualizada(null);
    }

    public static ConflictoDePresupuesto versionDesactualizada(Throwable causa) {
        return new ConflictoDePresupuesto(Motivo.VERSION_DESACTUALIZADA,
                "El presupuesto cambió mientras lo editabas. Vuelve a cargarlo e inténtalo de nuevo.", causa);
    }

    public Motivo motivo() {
        return motivo;
    }
}