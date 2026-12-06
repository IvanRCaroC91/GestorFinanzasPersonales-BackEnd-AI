package com.smartkash.finanzas.movimientos.aplicacion;

import com.smartkash.finanzas.categorias.dominio.Categoria;
import com.smartkash.finanzas.categorias.dominio.CategoriaNoEncontrada;
import com.smartkash.finanzas.categorias.dominio.TipoDeCategoria;
import com.smartkash.finanzas.categorias.puertos.RepositorioCategorias;
import com.smartkash.finanzas.movimientos.dominio.ReglaDeMovimientoIncumplida;
import com.smartkash.finanzas.movimientos.dominio.ReglaDeMovimientoIncumplida.Motivo;

import java.util.UUID;

/**
 * Comprueba que una categoría es del usuario y del tipo que exige la operación.
 */
final class ReglasDeCategorias {

    private ReglasDeCategorias() {
    }

    /**
     * @throws CategoriaNoEncontrada        si no existe o es de otro usuario
     * @throws ReglaDeMovimientoIncumplida si no es del tipo esperado
     */
    static void exigir(RepositorioCategorias categorias, UUID usuarioId, UUID categoriaId, TipoDeCategoria tipo) {
        Categoria categoria = categorias.buscar(usuarioId, categoriaId).orElseThrow(CategoriaNoEncontrada::new);
        if (categoria.tipo() != tipo) {
            throw new ReglaDeMovimientoIncumplida(tipo == TipoDeCategoria.INGRESO
                    ? Motivo.CATEGORIA_NO_ES_DE_INGRESO
                    : Motivo.CATEGORIA_NO_ES_DE_GASTO);
        }
    }
}
