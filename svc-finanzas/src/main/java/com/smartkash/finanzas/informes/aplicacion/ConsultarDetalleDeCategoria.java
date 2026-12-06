package com.smartkash.finanzas.informes.aplicacion;

import com.smartkash.finanzas.categorias.dominio.CategoriaNoEncontrada;
import com.smartkash.finanzas.categorias.puertos.RepositorioCategorias;
import com.smartkash.finanzas.informes.dominio.DetalleDeCategoria;
import com.smartkash.finanzas.informes.puertos.LecturaDeInformes;

import java.time.YearMonth;
import java.util.Objects;
import java.util.UUID;

/**
 * Caso de uso: ver los productos comprados en un mes dentro de una categoría, con su comercio.
 */
public class ConsultarDetalleDeCategoria {

    private final LecturaDeInformes lectura;
    private final RepositorioCategorias categorias;

    public ConsultarDetalleDeCategoria(LecturaDeInformes lectura, RepositorioCategorias categorias) {
        this.lectura = Objects.requireNonNull(lectura, "La lectura es obligatoria");
        this.categorias = Objects.requireNonNull(categorias, "El repositorio de categorías es obligatorio");
    }

    /**
     * @throws CategoriaNoEncontrada si la categoría no existe o es de otro usuario
     */
    public DetalleDeCategoria consultar(UUID usuarioId, UUID categoriaId, YearMonth mes) {
        Objects.requireNonNull(usuarioId, "El usuario es obligatorio");
        Objects.requireNonNull(categoriaId, "La categoría es obligatoria");
        Objects.requireNonNull(mes, "El mes es obligatorio");
        categorias.buscar(usuarioId, categoriaId).orElseThrow(CategoriaNoEncontrada::new);
        return new DetalleDeCategoria(categoriaId, mes, lectura.lineasDeCategoria(usuarioId, categoriaId, mes));
    }
}
