package com.smartkash.finanzas.informes.dominio;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;

/**
 * Ingresos y gastos de los doce meses que terminan en el mes consultado, con la variación del
 * gasto frente al mes anterior y frente al promedio de los tres meses previos.
 *
 * <p>Las variaciones son porcentajes con dos decimales, HALF_UP, y pueden ser negativas. Si el
 * denominador es cero no hay con qué comparar: la variación es {@code null} («sin datos»), nunca
 * 0 % ni infinito.</p>
 *
 * @param meses los doce meses, consecutivos y del más antiguo al consultado
 */
public record Evolucion(List<MesDeEvolucion> meses) {

    public static final int MESES = 12;
    private static final BigDecimal TRES = BigDecimal.valueOf(3);

    public Evolucion {
        meses = List.copyOf(Objects.requireNonNull(meses, "Los meses son obligatorios"));
        if (meses.size() != MESES) {
            throw new IllegalArgumentException("La evolución lleva exactamente " + MESES + " meses");
        }
        for (int i = 1; i < meses.size(); i++) {
            if (!meses.get(i).mes().equals(meses.get(i - 1).mes().plusMonths(1))) {
                throw new IllegalArgumentException("Los meses deben ser consecutivos y estar ordenados");
            }
        }
    }

    /** {@code (actual − anterior) / anterior × 100}; {@code null} si el mes anterior no tuvo gasto. */
    public BigDecimal variacionMesAnterior() {
        return variacion(gasto(MESES - 1), gasto(MESES - 2));
    }

    /**
     * {@code (actual − promedio) / promedio × 100}, con el promedio de los tres meses previos;
     * {@code null} si esos tres meses no tuvieron gasto.
     */
    public BigDecimal variacionPromedio3Meses() {
        BigDecimal suma = gasto(MESES - 2).add(gasto(MESES - 3)).add(gasto(MESES - 4));
        // Multiplicar el actual por 3 en vez de dividir la suma evita redondear el promedio.
        return variacion(gasto(MESES - 1).multiply(TRES), suma);
    }

    private BigDecimal gasto(int indice) {
        return meses.get(indice).gastos();
    }

    private static BigDecimal variacion(BigDecimal actual, BigDecimal base) {
        if (base.signum() == 0) {
            return null;
        }
        return Cifras.porcentaje(actual.subtract(base), base);
    }
}
