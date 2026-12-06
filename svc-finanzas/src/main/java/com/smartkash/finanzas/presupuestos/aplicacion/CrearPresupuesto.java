package com.smartkash.finanzas.presupuestos.aplicacion;

import com.smartkash.finanzas.categorias.dominio.Categoria;
import com.smartkash.finanzas.categorias.dominio.CategoriaNoEncontrada;
import com.smartkash.finanzas.categorias.dominio.TipoDeCategoria;
import com.smartkash.finanzas.categorias.puertos.RepositorioCategorias;
import com.smartkash.finanzas.presupuestos.dominio.CategoriaNoEsDeGasto;
import com.smartkash.finanzas.presupuestos.dominio.ConflictoDePresupuesto;
import com.smartkash.finanzas.presupuestos.dominio.Presupuesto;
import com.smartkash.finanzas.presupuestos.puertos.RepositorioPresupuestos;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.Objects;
import java.util.UUID;

/**
 * Caso de uso: definir el presupuesto de una categoría de gasto en un mes.
 */
public class CrearPresupuesto {

    private final RepositorioPresupuestos presupuestos;
    private final RepositorioCategorias categorias;

    public CrearPresupuesto(RepositorioPresupuestos presupuestos, RepositorioCategorias categorias) {
        this.presupuestos = Objects.requireNonNull(presupuestos, "El repositorio de presupuestos es obligatorio");
        this.categorias = Objects.requireNonNull(categorias, "El repositorio de categorías es obligatorio");
    }

    /**
     * @throws CategoriaNoEncontrada  si la categoría no existe o es de otro usuario
     * @throws CategoriaNoEsDeGasto   si la categoría es de ingreso
     * @throws ConflictoDePresupuesto si ya existe un presupuesto para esa categoría y ese mes
     */
    public Presupuesto crear(UUID usuarioId, UUID categoriaId, YearMonth mes, BigDecimal limite) {
        Objects.requireNonNull(usuarioId, "El usuario es obligatorio");
        Objects.requireNonNull(categoriaId, "La categoría es obligatoria");

        Categoria categoria = categorias.buscar(usuarioId, categoriaId)
                .orElseThrow(CategoriaNoEncontrada::new);
        if (categoria.tipo() != TipoDeCategoria.GASTO) {
            throw new CategoriaNoEsDeGasto();
        }

        Presupuesto nuevo = new Presupuesto(UUID.randomUUID(), categoriaId, mes, limite, 0L);
        if (presupuestos.existe(usuarioId, categoriaId, mes)) {
            throw ConflictoDePresupuesto.duplicado();
        }
        return presupuestos.guardar(usuarioId, nuevo);
    }
}