package com.smartkash.finanzas.metas.dominio;

import java.util.Objects;

/**
 * Una operación sobre una meta con datos bien formados que incumple una regla de negocio. El
 * motivo viaja como código en la respuesta, para que la pantalla reaccione sin leer el texto.
 */
public class ReglaDeMetaIncumplida extends RuntimeException {

    /** Regla incumplida, con el mensaje para la persona. */
    public enum Motivo {
        FECHA_OBJETIVO_PASADA("La fecha objetivo no puede estar en el pasado."),
        FECHA_FUTURA("La fecha del aporte no puede ser posterior a hoy."),
        RETIRO_SUPERA_LO_APORTADO("No puedes retirar más de lo que llevas aportado a la meta."),
        META_CANCELADA("La meta está cancelada y no admite aportes.");

        private final String mensaje;

        Motivo(String mensaje) {
            this.mensaje = mensaje;
        }
    }

    private final Motivo motivo;

    public ReglaDeMetaIncumplida(Motivo motivo) {
        super(Objects.requireNonNull(motivo, "El motivo es obligatorio").mensaje);
        this.motivo = motivo;
    }

    public Motivo motivo() {
        return motivo;
    }
}
