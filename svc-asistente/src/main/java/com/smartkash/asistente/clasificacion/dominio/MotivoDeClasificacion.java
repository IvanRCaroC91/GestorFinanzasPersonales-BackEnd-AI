package com.smartkash.asistente.clasificacion.dominio;

/**
 * Motivo interno de una clasificación. No se expone en la API: diferencia los casos agrupados
 * bajo el origen {@code NINGUNA}.
 */
public enum MotivoDeClasificacion {

    /** El proveedor eligió una categoría válida. */
    RESPUESTA_DEL_PROVEEDOR(true),
    /** No se recibieron categorías candidatas. */
    SIN_CANDIDATAS(false),
    /** El usuario no autorizó el uso de IA, o no se pudo comprobar. */
    SIN_CONSENTIMIENTO(false),
    /** El usuario agotó su cuota diaria de solicitudes. */
    CUOTA_AGOTADA(false),
    /** El proveedor no encontró ninguna categoría adecuada. */
    SIN_RESPUESTA_DEL_PROVEEDOR(false),
    /** El proveedor respondió una categoría ajena a las candidatas o una confianza imposible. */
    RESPUESTA_DESCARTADA(false),
    /** El proveedor falló o no respondió dentro del tiempo máximo. */
    FALLO_DEL_PROVEEDOR(false);

    private final boolean conCategoria;

    MotivoDeClasificacion(boolean conCategoria) {
        this.conCategoria = conCategoria;
    }

    /** Indica si este motivo acompaña a un resultado con categoría. */
    public boolean conCategoria() {
        return conCategoria;
    }
}
