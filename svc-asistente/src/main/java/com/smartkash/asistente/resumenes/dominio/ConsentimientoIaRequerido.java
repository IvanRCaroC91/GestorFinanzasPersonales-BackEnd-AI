package com.smartkash.asistente.resumenes.dominio;

/** El usuario no autorizó el uso de IA con sus datos. La web lo traduce a 403. */
public class ConsentimientoIaRequerido extends RuntimeException {

    /** Crea el error con un mensaje apto para el usuario. */
    public ConsentimientoIaRequerido() {
        super("Para generar el resumen debes autorizar el uso de IA con tus datos.");
    }
}
