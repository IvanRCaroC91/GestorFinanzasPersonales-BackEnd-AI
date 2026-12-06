package com.smartkash.finanzas.movimientos.dominio;

import java.util.Objects;

/**
 * Indica que la operación choca con el estado actual de un comercio.
 */
public class ConflictoDeComercio extends RuntimeException {

    public enum Motivo {
        NOMBRE_REPETIDO,
        VERSION_DESACTUALIZADA
    }

    private final Motivo motivo;

    private ConflictoDeComercio(Motivo motivo, String mensaje, Throwable causa) {
        super(mensaje, causa);
        this.motivo = Objects.requireNonNull(motivo, "El motivo es obligatorio");
    }

    public static ConflictoDeComercio nombreRepetido() {
        return nombreRepetido(null);
    }

    public static ConflictoDeComercio nombreRepetido(Throwable causa) {
        return new ConflictoDeComercio(Motivo.NOMBRE_REPETIDO, "Ya tienes un comercio con ese nombre.", causa);
    }

    public static ConflictoDeComercio versionDesactualizada() {
        return versionDesactualizada(null);
    }

    public static ConflictoDeComercio versionDesactualizada(Throwable causa) {
        return new ConflictoDeComercio(Motivo.VERSION_DESACTUALIZADA,
                "El comercio cambió mientras lo editabas. Vuelve a cargarlo e inténtalo de nuevo.", causa);
    }

    public Motivo motivo() {
        return motivo;
    }
}
