package com.smartkash.finanzas.categorias.dominio;

import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

/**
 * Las categorías con las que empieza cada persona.
 *
 * <p>Por qué es {@code final} y tiene el constructor privado: solo agrupa un método estático.
 * No tiene sentido heredar de ella ni crear objetos.</p>
 */

public final class CategoriasPorDefecto {

    private CategoriasPorDefecto(){}

    /**
     * Crea las categorías iniciales, con identificadores nuevos en cada llamada porque cada
     * persona tiene sus propias filas.
     *
     * @return las categorías de ingreso seguidas de las de gasto
     */

    public static List<Categoria> nuevas(){
        return Stream.concat(
                Stream.of("Salario", "Inversiones", "Otros Ingresos").map(nombre -> nueva(TipoDeCategoria.INGRESO, nombre)),
                Stream.of("Seguros", "Tecnología", "Mercado","Aseo", "Ropa", "Cafetería","Servicios","Mascotas", "Transporte", "Educación").map(nombre -> nueva(TipoDeCategoria.GASTO, nombre)))
                .toList();
    }

    private static Categoria nueva(TipoDeCategoria tipo, String nombre){
        return new Categoria(UUID.randomUUID(), tipo, nombre, 0L);
    }
}
