package com.smartkash.asistente.resumenes.puertos;

/**
 * El servicio de finanzas no respondió o su respuesta no sirve. La web lo traduce a 503.
 *
 * <p>No lleva la causa original, porque su mensaje puede contener direcciones internas o cifras
 * del usuario.</p>
 */
public class FinanzasNoDisponible extends RuntimeException {

    /** Crea el error con un mensaje apto para el usuario. */
    public FinanzasNoDisponible() {
        super("No pudimos consultar tus movimientos en este momento. Inténtalo de nuevo más tarde.");
    }
}
