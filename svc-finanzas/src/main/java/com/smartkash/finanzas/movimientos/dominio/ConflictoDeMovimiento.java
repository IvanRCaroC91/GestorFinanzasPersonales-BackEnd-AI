package com.smartkash.finanzas.movimientos.dominio;

import java.util.Objects;

/**
 * Indica que la operación choca con el estado actual de un movimiento: otra persona o petición
 * lo cambió antes, o ya está anulado. La web lo responde con 409 y el {@link Motivo} como código.
 */
public class ConflictoDeMovimiento extends RuntimeException {

    public enum Motivo {
        VERSION_DESACTUALIZADA,
        MOVIMIENTO_ANULADO,
        YA_ANULADO
    }

    private final Motivo motivo;

    private ConflictoDeMovimiento(Motivo motivo, String mensaje, Throwable causa) {
        super(mensaje, causa);
        this.motivo = Objects.requireNonNull(motivo, "El motivo es obligatorio");
    }

    public static ConflictoDeMovimiento versionDesactualizada() {
        return versionDesactualizada(null);
    }

    public static ConflictoDeMovimiento versionDesactualizada(Throwable causa) {
        return new ConflictoDeMovimiento(Motivo.VERSION_DESACTUALIZADA,
                "El movimiento cambió mientras lo editabas. Vuelve a cargarlo e inténtalo de nuevo.", causa);
    }

    /** El movimiento está anulado y ya no admite cambios. */
    public static ConflictoDeMovimiento anulado() {
        return new ConflictoDeMovimiento(Motivo.MOVIMIENTO_ANULADO,
                "El movimiento está anulado y no se puede editar.", null);
    }

    /** Se pidió anular un movimiento que ya lo estaba. */
    public static ConflictoDeMovimiento yaAnulado() {
        return new ConflictoDeMovimiento(Motivo.YA_ANULADO, "El movimiento ya está anulado.", null);
    }

    public Motivo motivo() {
        return motivo;
    }
}
