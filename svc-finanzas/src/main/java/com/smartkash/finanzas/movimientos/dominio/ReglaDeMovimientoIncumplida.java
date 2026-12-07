package com.smartkash.finanzas.movimientos.dominio;

import java.util.Objects;

/**
 * Indica que los datos tienen buena forma pero incumplen una regla de los movimientos o de los
 * comercios. El {@link Motivo} permite al cliente distinguir el caso sin interpretar el texto.
 */
public class ReglaDeMovimientoIncumplida extends RuntimeException {

    public enum Motivo {
        CATEGORIA_NO_ES_DE_INGRESO("La categoría de un ingreso debe ser de ingreso."),
        CATEGORIA_NO_ES_DE_GASTO("La categoría de un gasto o de un comercio debe ser de gasto."),
        CATEGORIA_DEL_COMERCIO_OBLIGATORIA("El comercio es nuevo: indica su categoría por defecto."),
        FECHA_FUTURA("La fecha no puede ser posterior a hoy."),
        FECHA_DEMASIADO_ANTIGUA("La fecha no puede ser de hace más de diez años."),
        RANGO_DE_FECHAS_INVALIDO("La fecha inicial no puede ser posterior a la final."),
        CAMPOS_DE_GASTO_EN_UN_INGRESO("Un ingreso no lleva comercio ni líneas."),
        CAMPOS_DE_INGRESO_EN_UN_GASTO("En un gasto el importe es la suma de las líneas y la categoría va en cada línea.");

        private final String mensaje;

        Motivo(String mensaje) {
            this.mensaje = mensaje;
        }
    }

    private final Motivo motivo;

    public ReglaDeMovimientoIncumplida(Motivo motivo) {
        super(Objects.requireNonNull(motivo, "El motivo es obligatorio").mensaje);
        this.motivo = motivo;
    }

    public Motivo motivo() {
        return motivo;
    }
}
