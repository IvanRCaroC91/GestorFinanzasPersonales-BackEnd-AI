package com.smartkash.finanzas.categorias.dominio;

import java.util.List;
import java.util.UUID;

/**
 * Las categorías con las que empieza cada persona, con su color y su ícono.
 *
 * <p>Por qué es {@code final} y tiene el constructor privado: solo agrupa un método estático.
 * No tiene sentido heredar de ella ni crear objetos.</p>
 */
public final class CategoriasPorDefecto {

    /** Datos de una categoría inicial; el identificador se genera al sembrar. */
    private record Plantilla(TipoDeCategoria tipo, String nombre, String color, String icono) {
    }

    private static final List<Plantilla> PLANTILLAS = List.of(
            new Plantilla(TipoDeCategoria.INGRESO, "Salario", "#2E7D32", "briefcase"),
            new Plantilla(TipoDeCategoria.INGRESO, "Inversiones", "#1565C0", "trending-up"),
            new Plantilla(TipoDeCategoria.INGRESO, "Otros Ingresos", "#00897B", "plus-circle"),
            new Plantilla(TipoDeCategoria.GASTO, "Seguros", "#5E35B1", "shield"),
            new Plantilla(TipoDeCategoria.GASTO, "Tecnología", "#3949AB", "laptop"),
            new Plantilla(TipoDeCategoria.GASTO, "Mercado", "#43A047", "shopping-cart"),
            new Plantilla(TipoDeCategoria.GASTO, "Aseo", "#00ACC1", "spray-can"),
            new Plantilla(TipoDeCategoria.GASTO, "Ropa", "#D81B60", "shirt"),
            new Plantilla(TipoDeCategoria.GASTO, "Cafetería", "#6D4C41", "coffee"),
            new Plantilla(TipoDeCategoria.GASTO, "Servicios", "#FB8C00", "receipt"),
            new Plantilla(TipoDeCategoria.GASTO, "Mascotas", "#FDD835", "dog"),
            new Plantilla(TipoDeCategoria.GASTO, "Transporte", "#F4511E", "bus"),
            new Plantilla(TipoDeCategoria.GASTO, "Educación", "#8E24AA", "graduation-cap"));

    private CategoriasPorDefecto() {
    }

    /**
     * Crea las categorías iniciales, con identificadores nuevos en cada llamada porque cada
     * persona tiene sus propias filas.
     *
     * @return las categorías de ingreso seguidas de las de gasto
     */
    public static List<Categoria> nuevas() {
        return PLANTILLAS.stream()
                .map(p -> new Categoria(UUID.randomUUID(), p.tipo(), p.nombre(), p.color(), p.icono(), 0L))
                .toList();
    }
}
