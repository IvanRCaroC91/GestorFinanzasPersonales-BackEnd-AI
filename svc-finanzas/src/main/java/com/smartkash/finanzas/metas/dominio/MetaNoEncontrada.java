package com.smartkash.finanzas.metas.dominio;

/**
 * La meta no existe o es de otro usuario. Los dos casos se tratan igual para no revelar qué
 * identificadores existen.
 */
public class MetaNoEncontrada extends RuntimeException {

    public MetaNoEncontrada() {
        super("No encontramos la meta indicada.");
    }
}
