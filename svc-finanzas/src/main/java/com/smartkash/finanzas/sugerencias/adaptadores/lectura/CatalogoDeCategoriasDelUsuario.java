package com.smartkash.finanzas.sugerencias.adaptadores.lectura;

import com.smartkash.finanzas.categorias.dominio.Categoria;
import com.smartkash.finanzas.categorias.dominio.TipoDeCategoria;
import com.smartkash.finanzas.categorias.puertos.LecturaDeCategorias;
import com.smartkash.finanzas.sugerencias.dominio.CategoriaCandidata;
import com.smartkash.finanzas.sugerencias.dominio.TipoDeMovimiento;
import com.smartkash.finanzas.sugerencias.puertos.CatalogoDeCategorias;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * Obtiene las categorías candidatas a partir del puerto de lectura de categorías. Solo lee: no
 * siembra las categorías iniciales de quien aún no las tiene.
 */
@Component
class CatalogoDeCategoriasDelUsuario implements CatalogoDeCategorias {

    private final LecturaDeCategorias categorias;

    CatalogoDeCategoriasDelUsuario(LecturaDeCategorias categorias) {
        this.categorias = categorias;
    }

    /**
     * {@inheritDoc}
     *
     * <p>Se ordenan por nombre para que el proveedor reciba siempre la misma lista ante los
     * mismos datos.</p>
     */
    @Override
    public List<CategoriaCandidata> candidatas(UUID usuarioId, TipoDeMovimiento tipo) {
        TipoDeCategoria tipoDeCategoria = switch (tipo) {
            case INGRESO -> TipoDeCategoria.INGRESO;
            case GASTO -> TipoDeCategoria.GASTO;
        };
        return categorias.listar(usuarioId).stream()
                .filter(categoria -> categoria.tipo() == tipoDeCategoria)
                .sorted(Comparator.comparing(Categoria::nombre).thenComparing(Categoria::id))
                .map(categoria -> new CategoriaCandidata(categoria.id(), categoria.nombre()))
                .toList();
    }
}
