package com.smartkash.finanzas.movimientos.aplicacion;

import com.smartkash.finanzas.categorias.dominio.CategoriaNoEncontrada;
import com.smartkash.finanzas.categorias.dominio.TipoDeCategoria;
import com.smartkash.finanzas.categorias.puertos.RepositorioCategorias;
import com.smartkash.finanzas.movimientos.dominio.Comercio;
import com.smartkash.finanzas.movimientos.dominio.ComercioNoEncontrado;
import com.smartkash.finanzas.movimientos.dominio.ConflictoDeComercio;
import com.smartkash.finanzas.movimientos.dominio.ReglaDeMovimientoIncumplida;
import com.smartkash.finanzas.movimientos.puertos.RepositorioComercios;

import java.util.Objects;
import java.util.UUID;

/**
 * Caso de uso: cambiar la categoría por defecto de un comercio. Los gastos ya registrados no
 * cambian; la nueva categoría solo se propone en las compras siguientes.
 */
public class CambiarCategoriaDeComercio {

    private final RepositorioComercios comercios;
    private final RepositorioCategorias categorias;

    public CambiarCategoriaDeComercio(RepositorioComercios comercios, RepositorioCategorias categorias) {
        this.comercios = Objects.requireNonNull(comercios, "El repositorio de comercios es obligatorio");
        this.categorias = Objects.requireNonNull(categorias, "El repositorio de categorías es obligatorio");
    }

    /**
     * @param version la que el cliente recibió al leer el comercio
     * @throws ComercioNoEncontrado         si no existe o es de otro usuario
     * @throws ConflictoDeComercio          si la versión está desactualizada
     * @throws CategoriaNoEncontrada        si la categoría no existe o es de otro usuario
     * @throws ReglaDeMovimientoIncumplida si la categoría no es de gasto
     */
    public Comercio cambiar(UUID usuarioId, UUID comercioId, UUID categoriaId, long version) {
        Objects.requireNonNull(usuarioId, "El usuario es obligatorio");
        Objects.requireNonNull(comercioId, "El comercio es obligatorio");
        Objects.requireNonNull(categoriaId, "La categoría es obligatoria");

        Comercio actual = comercios.buscar(usuarioId, comercioId).orElseThrow(ComercioNoEncontrado::new);
        if (actual.version() != version) {
            throw ConflictoDeComercio.versionDesactualizada();
        }
        if (actual.categoriaId().equals(categoriaId)) {
            return actual;
        }
        ReglasDeCategorias.exigir(categorias, usuarioId, categoriaId, TipoDeCategoria.GASTO);
        return comercios.actualizar(usuarioId, actual.conCategoria(categoriaId));
    }
}
