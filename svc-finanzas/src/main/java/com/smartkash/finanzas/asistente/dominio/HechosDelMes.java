package com.smartkash.finanzas.asistente.dominio;

import com.smartkash.finanzas.informes.dominio.GastoDeCategoria;
import com.smartkash.finanzas.informes.dominio.MesDeEvolucion;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.YearMonth;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Cifras del mes calculadas por el sistema, antes de cualquier IA. Son agregados: no llevan el
 * usuario, ni descripciones, ni cuentas. Toda cifra que aparezca en el texto debe salir de aquí.
 *
 * @param mes                  mes del resumen
 * @param ingresos             ingresos efectivos del mes
 * @param gastos               gastos efectivos del mes
 * @param balance              ingresos menos gastos; negativo si hubo déficit
 * @param variacionGasto       porcentaje del gasto frente al promedio de los tres meses anteriores,
 *                             o {@code null} si esos meses no tuvieron gasto
 * @param categoriaConMasGasto categoría de gasto con el mayor total del mes, o {@code null}
 * @param categoriaQueMasSubio categoría que más subió frente a su promedio de los tres meses
 *                             anteriores, o {@code null} si ninguna subió
 */
public record HechosDelMes(YearMonth mes, BigDecimal ingresos, BigDecimal gastos, BigDecimal balance,
                           BigDecimal variacionGasto, CategoriaDestacada categoriaConMasGasto,
                           SubidaDeCategoria categoriaQueMasSubio) {

    /** Meses anteriores con los que se calcula el promedio. */
    public static final int MESES_DEL_PROMEDIO = 3;

    private static final BigDecimal CIEN = BigDecimal.valueOf(100);
    private static final BigDecimal TRES = BigDecimal.valueOf(MESES_DEL_PROMEDIO);

    /**
     * Categoría con su gasto del mes.
     *
     * @param nombre nombre de la categoría
     * @param total  gasto del mes en la categoría
     */
    public record CategoriaDestacada(String nombre, BigDecimal total) {
    }

    /**
     * Categoría cuyo gasto subió frente a su promedio de los tres meses anteriores.
     *
     * @param nombre            nombre de la categoría
     * @param total             gasto del mes en la categoría
     * @param promedioTresMeses promedio de los tres meses anteriores, con dos decimales
     * @param variacion         porcentaje por encima del promedio, con dos decimales
     */
    public record SubidaDeCategoria(String nombre, BigDecimal total, BigDecimal promedioTresMeses,
                                    BigDecimal variacion) {
    }

    public HechosDelMes {
        Objects.requireNonNull(mes, "El mes es obligatorio");
        Objects.requireNonNull(ingresos, "Los ingresos son obligatorios");
        Objects.requireNonNull(gastos, "Los gastos son obligatorios");
        Objects.requireNonNull(balance, "El balance es obligatorio");
    }

    /**
     * Calcula los hechos a partir de las lecturas de informes.
     *
     * @param evolucion       los cuatro meses que terminan en el del resumen, en orden
     * @param delMes          gasto por categoría del mes
     * @param tresAnteriores  gasto por categoría de cada uno de los tres meses anteriores
     * @return los hechos del último mes de la evolución
     */
    public static HechosDelMes calcular(List<MesDeEvolucion> evolucion, List<GastoDeCategoria> delMes,
                                        List<List<GastoDeCategoria>> tresAnteriores) {
        if (evolucion.size() != MESES_DEL_PROMEDIO + 1 || tresAnteriores.size() != MESES_DEL_PROMEDIO) {
            throw new IllegalArgumentException("Se necesitan el mes y sus tres meses anteriores");
        }
        MesDeEvolucion actual = evolucion.getLast();
        BigDecimal gastoAnterior = evolucion.subList(0, MESES_DEL_PROMEDIO).stream()
                .map(MesDeEvolucion::gastos).reduce(BigDecimal.ZERO, BigDecimal::add);

        Comparator<GastoDeCategoria> porTotal = Comparator.comparing(GastoDeCategoria::total)
                .reversed().thenComparing(GastoDeCategoria::nombre);
        CategoriaDestacada conMasGasto = delMes.stream()
                .filter(gasto -> gasto.total().signum() > 0)
                .min(porTotal)
                .map(gasto -> new CategoriaDestacada(gasto.nombre(), gasto.total()))
                .orElse(null);

        return new HechosDelMes(actual.mes(), actual.ingresos(), actual.gastos(),
                actual.ingresos().subtract(actual.gastos()), variacion(actual.gastos(), gastoAnterior),
                conMasGasto, queMasSubio(delMes, tresAnteriores));
    }

    /**
     * Cifras que el texto puede mencionar, escritas con {@link FormatoDeCifras}: los importes, los
     * porcentajes, el año y el número del mes.
     */
    public Set<String> cifrasPermitidas() {
        Set<String> cifras = new HashSet<>();
        cifras.add(String.valueOf(mes.getYear()));
        cifras.add(String.valueOf(mes.getMonthValue()));
        for (BigDecimal dinero : List.of(ingresos, gastos, balance)) {
            cifras.add(sinSimbolo(dinero));
        }
        if (variacionGasto != null) {
            cifras.add(FormatoDeCifras.porcentaje(variacionGasto));
        }
        if (categoriaConMasGasto != null) {
            cifras.add(sinSimbolo(categoriaConMasGasto.total()));
        }
        if (categoriaQueMasSubio != null) {
            cifras.add(sinSimbolo(categoriaQueMasSubio.total()));
            cifras.add(sinSimbolo(categoriaQueMasSubio.promedioTresMeses()));
            cifras.add(FormatoDeCifras.porcentaje(categoriaQueMasSubio.variacion()));
        }
        return Set.copyOf(cifras);
    }

    private static SubidaDeCategoria queMasSubio(List<GastoDeCategoria> delMes,
                                                 List<List<GastoDeCategoria>> tresAnteriores) {
        Map<UUID, BigDecimal> anterior = new HashMap<>();
        tresAnteriores.forEach(mes -> mes.forEach(gasto -> anterior.merge(gasto.categoriaId(), gasto.total(),
                BigDecimal::add)));
        return delMes.stream()
                .filter(gasto -> anterior.getOrDefault(gasto.categoriaId(), BigDecimal.ZERO).signum() > 0)
                .map(gasto -> {
                    BigDecimal suma = anterior.get(gasto.categoriaId());
                    return new SubidaDeCategoria(gasto.nombre(), gasto.total(),
                            suma.divide(TRES, 2, RoundingMode.HALF_UP), variacion(gasto.total(), suma));
                })
                .filter(subida -> subida.variacion().signum() > 0)
                .max(Comparator.comparing(SubidaDeCategoria::variacion)
                        .thenComparing(SubidaDeCategoria::nombre, Comparator.reverseOrder()))
                .orElse(null);
    }

    /**
     * Porcentaje del valor del mes frente al promedio de tres meses, sin redondear el promedio:
     * {@code (actual × 3 − suma) / suma × 100}.
     */
    private static BigDecimal variacion(BigDecimal actual, BigDecimal sumaDeTresMeses) {
        if (sumaDeTresMeses.signum() == 0) {
            return null;
        }
        return actual.multiply(TRES).subtract(sumaDeTresMeses).multiply(CIEN)
                .divide(sumaDeTresMeses, 2, RoundingMode.HALF_UP);
    }

    private static String sinSimbolo(BigDecimal dinero) {
        return FormatoDeCifras.dinero(dinero).substring(1);
    }
}
