package com.smartkash.finanzas.cuentas.dominio;

import java.util.Objects;

/**
 * Aviso de que una cuenta no se puede crear o cambiar porque choca con otra que la persona ya
 * tiene.
 *
 * <p>Qué es una excepción: un objeto que se lanza para cortar el flujo normal y avisar de que
 * algo no se puede hacer. Esta es una excepción del negocio: dice qué regla se incumplió, no
 * qué falló técnicamente.</p>
 *
 * <p>Por qué no habla de HTTP: el dominio solo sabe que hay un conflicto y de qué clase
 * ({@link Motivo}). La capa web decide cómo mostrarlo a quien llama.</p>
 *
 * <p>Por qué es una excepción no comprobada ({@code RuntimeException}): no obliga a declarar
 * {@code throws} en cada capa intermedia (puerto, caso de uso). La atrapa solo quien sabe qué
 * hacer con ella.</p>
 *
 * <p>Por qué fábricas estáticas y un constructor privado: el texto de cada conflicto vive en un
 * solo sitio. Lo usan el caso de uso (al comprobar antes de guardar) y el adaptador de la base
 * de datos (cuando lo impide un índice único), y los dos dan el mismo mensaje.</p>
 */
public class ConflictoDeCuenta extends RuntimeException {

    /** Clases de conflicto que puede haber. */
    public enum Motivo {

        /** La persona ya tiene una cuenta con ese nombre, sin distinguir mayúsculas. */
        NOMBRE_REPETIDO,

        /** La persona ya tiene una cuenta predeterminada. */
        PREDETERMINADA_EXISTENTE
    }

    private final Motivo motivo;

    private ConflictoDeCuenta(Motivo motivo, String mensaje, Throwable causa) {
        super(mensaje, causa);
        this.motivo = Objects.requireNonNull(motivo, "El motivo es obligatorio");
    }

    /**
     * Conflicto de nombre repetido detectado al comprobar antes de guardar.
     *
     * @return el conflicto de nombre repetido
     */
    public static ConflictoDeCuenta nombreRepetido() {
        return nombreRepetido(null);
    }

    /**
     * Conflicto de nombre repetido detectado por la base de datos.
     *
     * @param causa el fallo técnico original, que se conserva para el registro del servidor
     * @return el conflicto de nombre repetido
     */
    public static ConflictoDeCuenta nombreRepetido(Throwable causa) {
        return new ConflictoDeCuenta(Motivo.NOMBRE_REPETIDO,
                "Ya tienes una cuenta con ese nombre.", causa);
    }

    /**
     * Conflicto de cuenta predeterminada ya existente, detectado al comprobar antes de guardar.
     *
     * @return el conflicto de cuenta predeterminada ya existente
     */
    public static ConflictoDeCuenta predeterminadaExistente() {
        return predeterminadaExistente(null);
    }

    /**
     * Conflicto de cuenta predeterminada ya existente, detectado por la base de datos.
     *
     * @param causa el fallo técnico original, que se conserva para el registro del servidor
     * @return el conflicto de cuenta predeterminada ya existente
     */
    public static ConflictoDeCuenta predeterminadaExistente(Throwable causa) {
        return new ConflictoDeCuenta(Motivo.PREDETERMINADA_EXISTENTE,
                "Ya tienes una cuenta predeterminada.", causa);
    }

    /**
     * Clase del conflicto. La capa web la usa como código de error de la respuesta.
     *
     * @return la clase de conflicto
     */
    public Motivo motivo() {
        return motivo;
    }
}
