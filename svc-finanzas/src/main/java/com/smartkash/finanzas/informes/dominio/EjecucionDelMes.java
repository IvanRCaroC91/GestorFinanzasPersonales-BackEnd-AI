package com.smartkash.finanzas.informes.dominio;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * Ejecución de todos los presupuestos de un mes.
 *
 * <p>El gasto en categorías sin presupuesto se informa aparte, en
 * {@code gastoNoPresupuestado}, para no mezclarlo con el ejecutado presupuestado ni ocultarlo.</p>
 *
 * @param categorias una por presupuesto del mes; se ordenan de mayor a menor porcentaje y,
 *                   a igual porcentaje, por nombre
 */
public record EjecucionDelMes(YearMonth mes, List<EjecucionDeCategoria> categorias, BigDecimal gastoNoPresupuestado) {

    public EjecucionDelMes {
        Objects.requireNonNull(mes, "El mes es obligatorio");
        Objects.requireNonNull(categorias, "Las categorías son obligatorias");
        categorias = categorias.stream()
                .sorted(Comparator.comparing(EjecucionDeCategoria::porcentaje).reversed()
                        .thenComparing(EjecucionDeCategoria::nombre, String.CASE_INSENSITIVE_ORDER))
                .toList();
        gastoNoPresupuestado = Cifras.dinero(gastoNoPresupuestado, "El gasto no presupuestado");
    }

    /** Suma de los límites del mes. */
    public BigDecimal totalPlanificado() {
        return sumar(categorias.stream().map(EjecucionDeCategoria::limite).toList());
    }

    /** Suma de lo ejecutado en las categorías con presupuesto. */
    public BigDecimal totalEjecutadoPresupuestado() {
        return sumar(categorias.stream().map(EjecucionDeCategoria::ejecutado).toList());
    }

    private static BigDecimal sumar(List<BigDecimal> valores) {
        return valores.stream().reduce(BigDecimal.ZERO, BigDecimal::add).setScale(Cifras.DECIMALES);
    }
}
