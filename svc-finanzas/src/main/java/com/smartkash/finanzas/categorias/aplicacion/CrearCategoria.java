package com.smartkash.finanzas.categorias.aplicacion;

import com.smartkash.finanzas.categorias.dominio.Categoria;
import com.smartkash.finanzas.categorias.dominio.ConflictoDeCategoria;
import com.smartkash.finanzas.categorias.dominio.TipoDeCategoria;
import com.smartkash.finanzas.categorias.puertos.RepositorioCategorias;

import java.util.Objects;
import java.util.UUID;

/**
 * Caso de uso: crear una categoría propia.
 *
 * <p>El dueño llega del token de acceso, nunca de lo que escribió el cliente.</p>
 */
public class CrearCategoria {

    private final RepositorioCategorias categorias;

    public CrearCategoria(RepositorioCategorias categorias) {
        this.categorias = Objects.requireNonNull(categorias, "El repositorio es obligatorio");
    }

    /**
     * @param color opcional, {@code #RRGGBB}
     * @param icono opcional, código del ícono
     * @return la categoría creada
     * @throws ConflictoDeCategoria     si ya usa ese nombre en ese tipo
     * @throws IllegalArgumentException si el nombre, el color o el ícono son inválidos
     */
    public Categoria crear(UUID usuarioId, TipoDeCategoria tipo, String nombre, String color, String icono) {
        Objects.requireNonNull(usuarioId, "El usuario es obligatorio");
        Categoria nueva = new Categoria(UUID.randomUUID(), tipo, nombre, color, icono, 0L);
        if (categorias.existeNombre(usuarioId, nueva.tipo(), nueva.nombre(), null)) {
            throw ConflictoDeCategoria.nombreRepetido();
        }
        return categorias.guardar(usuarioId, nueva);
    }
}