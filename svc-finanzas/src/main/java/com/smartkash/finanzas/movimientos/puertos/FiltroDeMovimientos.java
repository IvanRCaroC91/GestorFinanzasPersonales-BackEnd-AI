package com.smartkash.finanzas.movimientos.puertos;

import com.smartkash.finanzas.movimientos.dominio.TipoDeMovimiento;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Criterios para buscar movimientos. Cada campo es opcional: {@code null} no filtra.
 *
 * @param desde       fecha mínima, incluida
 * @param hasta       fecha máxima, incluida
 * @param categoriaId categoría del ingreso o de alguna línea del gasto
 */
public record FiltroDeMovimientos(LocalDate desde, LocalDate hasta, TipoDeMovimiento tipo,
                                  UUID categoriaId, UUID comercioId) {
}
