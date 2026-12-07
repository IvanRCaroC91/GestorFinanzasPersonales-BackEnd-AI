package com.smartkash.finanzas.metas.aplicacion;

/**
 * La clave de idempotencia ya se usó en esta operación con un contenido distinto. No se procesa
 * la solicitud: podría tratarse de dos operaciones diferentes con la misma clave por error.
 */
public class ClaveDeIdempotenciaReutilizada extends RuntimeException {

    public ClaveDeIdempotenciaReutilizada() {
        super("Esta clave de idempotencia ya se usó con otros datos. Usa una clave nueva para un aporte nuevo.");
    }
}
