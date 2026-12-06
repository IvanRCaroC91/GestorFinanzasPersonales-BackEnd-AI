package com.smartkash.finanzas.informes.dominio;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.stream.IntStream;

/**
 * Reparto del gasto del mes entre las categorías.
 *
 * <p>Cada participación es el total de la categoría sobre el total del mes, por cien, con dos
 * decimales. Redondear cada una por separado puede dejar la suma en 99,99 o 100,01; para que
 * sume exactamente 100 se usa el método del mayor resto: cada participación se trunca a la
 * centésima y las centésimas que faltan se dan a las de mayor parte descartada.</p>
 *
 * @param partes de mayor a menor total y, a igual total, por nombre
 */
public record Distribucion(List<Parte> partes) {

    private static final BigDecimal DIEZ_MIL = BigDecimal.valueOf(10_000);

    /**
     * Una categoría dentro del reparto.
     *
     * @param participacion porcentaje del gasto del mes, con dos decimales
     */
    public record Parte(GastoDeCategoria gasto, BigDecimal participacion) {
    }

    public Distribucion {
        partes = List.copyOf(Objects.requireNonNull(partes, "Las partes son obligatorias"));
    }

    /** Ordena los gastos y calcula sus participaciones. */
    public static Distribucion de(List<GastoDeCategoria> gastos) {
        List<GastoDeCategoria> ordenados = gastos.stream()
                .sorted(Comparator.comparing(GastoDeCategoria::total).reversed()
                        .thenComparing(GastoDeCategoria::nombre, String.CASE_INSENSITIVE_ORDER))
                .toList();
        BigDecimal total = ordenados.stream().map(GastoDeCategoria::total).reduce(BigDecimal.ZERO, BigDecimal::add);
        if (total.signum() == 0) {
            return new Distribucion(ordenados.stream()
                    .map(gasto -> new Parte(gasto, BigDecimal.ZERO.setScale(Cifras.DECIMALES)))
                    .toList());
        }

        // Participación exacta de cada categoría expresada en centésimas de punto (100 % = 10.000).
        BigDecimal[] exactas = ordenados.stream()
                .map(gasto -> gasto.total().multiply(DIEZ_MIL).divide(total, MathContext.DECIMAL64))
                .toArray(BigDecimal[]::new);
        long[] centesimas = new long[exactas.length];
        long asignadas = 0;
        for (int i = 0; i < exactas.length; i++) {
            centesimas[i] = exactas[i].setScale(0, RoundingMode.DOWN).longValueExact();
            asignadas += centesimas[i];
        }
        long faltan = Math.max(0, DIEZ_MIL.longValue() - asignadas);
        IntStream.range(0, exactas.length).boxed()
                .sorted(Comparator.comparing((Integer i) -> exactas[i].subtract(BigDecimal.valueOf(centesimas[i])))
                        .reversed())
                .limit(faltan)
                .forEach(i -> centesimas[i]++);

        return new Distribucion(IntStream.range(0, ordenados.size())
                .mapToObj(i -> new Parte(ordenados.get(i), BigDecimal.valueOf(centesimas[i], Cifras.DECIMALES)))
                .toList());
    }
}
