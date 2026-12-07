package com.smartkash.finanzas.sugerencias.dominio;

/**
 * Motivo interno de una sugerencia. No forma parte de la respuesta HTTP: sirve para las pruebas
 * y para los registros de operación, porque el origen {@code NINGUNA} agrupa casos muy distintos.
 */
public enum MotivoDeSugerencia {

    /** Se aplicó la categoría por defecto del comercio. */
    REGLA_DE_COMERCIO(true),
    /** El proveedor respondió una categoría válida. */
    RESPUESTA_DEL_PROVEEDOR(true),
    /** El usuario no tiene categorías del tipo del movimiento. */
    SIN_CANDIDATAS(false),
    /** El usuario no autorizó el uso de IA, o no se pudo comprobar. */
    SIN_CONSENTIMIENTO(false),
    /** El usuario agotó su cuota diaria de solicitudes a la IA. */
    CUOTA_AGOTADA(false),
    /** El proveedor no encontró ninguna categoría adecuada. */
    SIN_RESPUESTA_DEL_PROVEEDOR(false),
    /** El proveedor respondió algo fuera de las candidatas o con una confianza imposible. */
    RESPUESTA_DESCARTADA(false),
    /** El proveedor falló o no respondió dentro del tiempo máximo. */
    FALLO_DEL_PROVEEDOR(false);

    private final boolean conCategoria;

    MotivoDeSugerencia(boolean conCategoria) {
        this.conCategoria = conCategoria;
    }

    /** Indica si este motivo acompaña a una sugerencia con categoría. */
    public boolean conCategoria() {
        return conCategoria;
    }
}
