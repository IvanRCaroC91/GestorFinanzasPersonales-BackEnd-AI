package com.smartkash.finanzas.metas.puertos;

import java.util.function.Supplier;

/**
 * Ejecuta un trabajo como una unidad: si termina, se guarda todo; si lanza una excepción, no se
 * guarda nada. Permite que un caso de uso agrupe varias operaciones sin depender de Spring.
 */
public interface Transacciones {

    /** Ejecuta {@code trabajo} dentro de una transacción y devuelve su resultado. */
    <T> T ejecutar(Supplier<T> trabajo);
}
