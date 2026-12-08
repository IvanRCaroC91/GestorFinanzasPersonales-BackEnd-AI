package com.smartkash.finanzas.asistente.puertos;

import com.smartkash.finanzas.asistente.dominio.HechosDelMes;

/**
 * Puerto hacia el proveedor de IA que redacta el resumen. Recibe solo los hechos, que son
 * agregados sin datos personales. Hoy lo implementa un redactor simulado.
 */
public interface RedactorDeResumen {

    /**
     * Redacta el resumen a partir de los hechos.
     *
     * @param hechos cifras calculadas del mes
     * @return el texto; el caso de uso comprueba después que solo menciona cifras de los hechos
     * @throws RuntimeException si el proveedor falla; el caso de uso usa entonces la plantilla
     */
    String redactar(HechosDelMes hechos);
}
