package com.smartkash.finanzas.presupuestos.dominio;

/**
 * Cuántos presupuestos creó una copia y cuántos omitió porque ya existían en el destino.
 */
public record ResultadoCopia(int creados, int omitidos) {

    public ResultadoCopia {
        if (creados < 0 || omitidos < 0) {
            throw new IllegalArgumentException("Creados y omitidos no pueden ser negativos");
        }
    }

    /**
     * Calcula el resultado a partir de los presupuestos que había en el origen y los creados.
     *
     * @throws IllegalArgumentException si se crearon más de los que había en el origen
     */
    public static ResultadoCopia de(int enOrigen, int creados) {
        if (creados > enOrigen) {
            throw new IllegalArgumentException("No se pueden crear más presupuestos de los que hay en el origen");
        }
        return new ResultadoCopia(creados, enOrigen - creados);
    }
}
