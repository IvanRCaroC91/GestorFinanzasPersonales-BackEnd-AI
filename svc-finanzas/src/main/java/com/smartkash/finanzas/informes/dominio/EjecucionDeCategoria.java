package com.smartkash.finanzas.informes.dominio;

import java.math.BigDecimal;
import java.util.Objects;
import java.util.UUID;

/**
 * Ejecución del presupuesto de una categoría en un mes.
 *
 * <p>El ejecutado es la suma del valor de las líneas de los gastos efectivos del mes cuya
 * categoría es esta. El porcentaje se redondea a dos decimales (HALF_UP) y decide el estado:
 * por debajo de {@link #UMBRAL_CERCA}, OK; desde el umbral hasta el 100 % incluido, CERCA; por
 * encima del 100 %, EXCEDIDO.</p>
 *
 * @param limite    límite del presupuesto, mayor que cero
 * @param ejecutado gasto del mes en la categoría, cero o más
 */
public record EjecucionDeCategoria(UUID categoriaId, String nombre, BigDecimal limite, BigDecimal ejecutado) {

    /** Porcentaje a partir del cual el presupuesto está cerca de agotarse. */
    public static final BigDecimal UMBRAL_CERCA = BigDecimal.valueOf(80);

    public EjecucionDeCategoria {
        Objects.requireNonNull(categoriaId, "La categoría es obligatoria");
        Objects.requireNonNull(nombre, "El nombre es obligatorio");
        limite = Cifras.dinero(limite, "El límite");
        if (limite.signum() == 0) {
            throw new IllegalArgumentException("El límite debe ser mayor que cero");
        }
        ejecutado = Cifras.dinero(ejecutado, "El ejecutado");
    }

    /** Lo que queda por gastar; negativo si se superó el límite. */
    public BigDecimal disponible() {
        return limite.subtract(ejecutado);
    }

    /** Ejecutado sobre límite por cien, con dos decimales. */
    public BigDecimal porcentaje() {
        return Cifras.porcentaje(ejecutado, limite);
    }

    /** Estado según el porcentaje redondeado. */
    public EstadoDePresupuesto estado() {
        BigDecimal porcentaje = porcentaje();
        if (porcentaje.compareTo(Cifras.CIEN) > 0) {
            return EstadoDePresupuesto.EXCEDIDO;
        }
        return porcentaje.compareTo(UMBRAL_CERCA) >= 0 ? EstadoDePresupuesto.CERCA : EstadoDePresupuesto.OK;
    }
}
