package com.smartkash.finanzas.categorias.aplicacion;

import com.smartkash.finanzas.categorias.dominio.Categoria;
import com.smartkash.finanzas.categorias.dominio.CategoriasPorDefecto;
import com.smartkash.finanzas.categorias.dominio.TipoDeCategoria;
import com.smartkash.finanzas.categorias.puertos.RepositorioCategorias;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Caso de uso: ver las categorías. La primera vez crea las de por defecto.
 *
 * <p>Es Java puro: la configuración de Spring lo creará desde fuera.</p>
 */
public class ConsultarCategorias {

    private final RepositorioCategorias categorias;

    /** @param categorias puerto por el que se leen y guardan */
    public ConsultarCategorias(RepositorioCategorias categorias) {
        this.categorias = Objects.requireNonNull(categorias, "El repositorio es obligatorio");
    }

    /**
     * @param usuarioId dueño, tomado del token
     * @param tipo      filtro opcional; nulo devuelve ingresos y gastos
     * @return las categorías ordenadas por tipo y nombre
     */
    public List<Categoria> consultar(UUID usuarioId, TipoDeCategoria tipo) {
        Objects.requireNonNull(usuarioId, "El usuario es obligatorio");
        categorias.sembrarSiFalta(usuarioId, CategoriasPorDefecto.nuevas());
        return categorias.listar(usuarioId).stream()
                .filter(categoria -> tipo == null || categoria.tipo() == tipo)
                .sorted(Comparator.comparing(Categoria::tipo)
                        .thenComparing(Categoria::nombre, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }
}