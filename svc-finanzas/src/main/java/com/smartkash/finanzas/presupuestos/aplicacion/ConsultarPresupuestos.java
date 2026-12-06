package com.smartkash.finanzas.presupuestos.aplicacion;

import com.smartkash.finanzas.presupuestos.dominio.Presupuesto;
import com.smartkash.finanzas.presupuestos.puertos.RepositorioPresupuestos;

import java.time.YearMonth;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Caso de uso: consultar los presupuestos de un mes.
 */
public class ConsultarPresupuestos {

    private final RepositorioPresupuestos presupuestos;

    public ConsultarPresupuestos(RepositorioPresupuestos presupuestos) {
        this.presupuestos = Objects.requireNonNull(presupuestos, "El repositorio es obligatorio");
    }

    /** Devuelve los presupuestos del usuario en el mes, ordenados por categoría. */
    public List<Presupuesto> consultar(UUID usuarioId, YearMonth mes) {
        Objects.requireNonNull(usuarioId, "El usuario es obligatorio");
        Objects.requireNonNull(mes, "El mes es obligatorio");
        return presupuestos.listar(usuarioId, mes).stream()
                .sorted(Comparator.comparing(Presupuesto::categoriaId))
                .toList();
    }
}