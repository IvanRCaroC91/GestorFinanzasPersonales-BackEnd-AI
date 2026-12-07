package com.smartkash.finanzas.categorias.dominio;

import java.util.Objects;

/**
 * Aviso de que una categoría no se puede crear o cambiar porque incumple una regla.
 *
 * <p>Es una excepción: un objeto que se lanza para cortar el flujo normal. Hereda de
 * {@code RuntimeException}, así que las capas intermedias no tienen que declararla.</p>
 *
 * <p>No habla de HTTP: solo dice qué pasó ({@link Motivo}).</p>
 */

public class ConflictoDeCategoria extends RuntimeException {

    public enum Motivo{
        /** Ya existe una categoría de ese tipo con ese nombre. */
        NOMBRE_REPETIDO,
        /** La categoría cambió desde que la persona la leyó. */
        VERSION_DESACTUALIZADA,
        /** La usan movimientos, líneas de gasto, comercios o presupuestos: no se puede eliminar. */
        CATEGORIA_EN_USO
    }

    private final Motivo motivo;

    private ConflictoDeCategoria(Motivo motivo, String mensaje, Throwable causa) {
        super(mensaje, causa);
        this.motivo = Objects.requireNonNull(motivo, "El motivo es obligatorio");
    }

    /** Nombre repetido detectado antes de guardar. */
    public static ConflictoDeCategoria nombreRepetido(){
        return nombreRepetido(null);
    }

    /** Nombre repetido detectado por la base de datos; conserva la causa original. */
    public static ConflictoDeCategoria nombreRepetido(Throwable causa){
        return new ConflictoDeCategoria(Motivo.NOMBRE_REPETIDO, "Ya tienes una categoría con ese nombre.", causa);
    }

    /** Versión desactualizada detectada antes de guardar. */
    public static ConflictoDeCategoria versionDesactualizada(){
        return versionDesactualizada(null);
    }

    /** Versión desactualizada detectada por la base de datos; conserva la causa original. */
    public static ConflictoDeCategoria versionDesactualizada(Throwable causa){
        return new ConflictoDeCategoria(Motivo.VERSION_DESACTUALIZADA, "La categoría cambió mientras la editabas. Vuelve a cargarla e inténtalo de nuevo.", causa);
    }


    /** Categoría en uso detectada antes de eliminar. */
    public static ConflictoDeCategoria enUso() {
        return enUso(null);
    }

    /** Categoría en uso detectada por la base de datos al eliminar; conserva la causa original. */
    public static ConflictoDeCategoria enUso(Throwable causa) {
        return new ConflictoDeCategoria(Motivo.CATEGORIA_EN_USO,
                "La categoría tiene movimientos, comercios o presupuestos y no se puede eliminar.", causa);
    }

    /** La clase de conflicto; la web la usará como código de error. */
    public Motivo motivo() {
        return motivo;
    }

}
