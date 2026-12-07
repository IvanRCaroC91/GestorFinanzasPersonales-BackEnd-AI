package com.smartkash.finanzas.metas.dominio;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.Objects;
import java.util.UUID;

/**
 * Meta de ahorro: reunir un objetivo antes de una fecha.
 *
 * <p>Reglas:</p>
 * <ul>
 *   <li>progreso = aportado / objetivo × 100, con dos decimales; puede pasar de 100;</li>
 *   <li>meses restantes = meses completos entre hoy y la fecha objetivo, mínimo 1;</li>
 *   <li>aporte mensual requerido = (objetivo − aportado) / meses restantes, nunca negativo y
 *       redondeado hacia arriba al centavo, para que aportándolo se llegue a la meta;</li>
 *   <li>lo aportado nunca es negativo: un retiro no puede superar lo que hay.</li>
 * </ul>
 *
 * @param aportado  suma de los aportes menos los retiros
 * @param cancelada si la persona abandonó la meta
 */
public record Meta(UUID id, String nombre, BigDecimal objetivo, LocalDate fechaObjetivo, BigDecimal aportado,
                   boolean cancelada) {

    /** Zona en la que se decide qué día es hoy. */
    public static final ZoneId ZONA_CONTABLE = ZoneId.of("America/Bogota");
    public static final int LARGO_MAXIMO_DEL_NOMBRE = 60;
    public static final int DIGITOS_ENTEROS = Dinero.DIGITOS_ENTEROS;
    public static final int DECIMALES = Dinero.DECIMALES;

    private static final BigDecimal CIEN = BigDecimal.valueOf(100);

    public Meta {
        Objects.requireNonNull(id, "El identificador es obligatorio");
        Objects.requireNonNull(nombre, "El nombre es obligatorio");
        nombre = nombre.strip();
        if (nombre.isEmpty() || nombre.length() > LARGO_MAXIMO_DEL_NOMBRE) {
            throw new IllegalArgumentException("El nombre debe tener entre 1 y " + LARGO_MAXIMO_DEL_NOMBRE + " caracteres");
        }
        objetivo = Dinero.positivo(objetivo, "El objetivo");
        Objects.requireNonNull(fechaObjetivo, "La fecha objetivo es obligatoria");
        aportado = Dinero.conDosDecimales(aportado, "Lo aportado");
        if (aportado.signum() < 0) {
            throw new IllegalArgumentException("Lo aportado no puede ser negativo");
        }
    }

    /**
     * Crea una meta sin aportes.
     *
     * @throws ReglaDeMetaIncumplida si la fecha objetivo es anterior a hoy
     */
    public static Meta nueva(UUID id, String nombre, BigDecimal objetivo, LocalDate fechaObjetivo, LocalDate hoy) {
        Objects.requireNonNull(fechaObjetivo, "La fecha objetivo es obligatoria");
        if (fechaObjetivo.isBefore(hoy)) {
            throw new ReglaDeMetaIncumplida(ReglaDeMetaIncumplida.Motivo.FECHA_OBJETIVO_PASADA);
        }
        return new Meta(id, nombre, objetivo, fechaObjetivo, BigDecimal.ZERO, false);
    }

    /**
     * Devuelve la meta con el aporte o el retiro aplicado; la original no cambia.
     *
     * @throws ReglaDeMetaIncumplida si la meta está cancelada, la fecha es futura o el retiro
     *                               supera lo aportado
     */
    public Meta con(Aporte aporte, LocalDate hoy) {
        Objects.requireNonNull(aporte, "El aporte es obligatorio");
        if (cancelada) {
            throw new ReglaDeMetaIncumplida(ReglaDeMetaIncumplida.Motivo.META_CANCELADA);
        }
        if (aporte.fecha().isAfter(hoy)) {
            throw new ReglaDeMetaIncumplida(ReglaDeMetaIncumplida.Motivo.FECHA_FUTURA);
        }
        BigDecimal nuevoAportado = aportado.add(aporte.efecto());
        if (nuevoAportado.signum() < 0) {
            throw new ReglaDeMetaIncumplida(ReglaDeMetaIncumplida.Motivo.RETIRO_SUPERA_LO_APORTADO);
        }
        return new Meta(id, nombre, objetivo, fechaObjetivo, nuevoAportado, false);
    }

    /** Porcentaje del objetivo ya reunido, con dos decimales. */
    public BigDecimal progreso() {
        return aportado.multiply(CIEN).divide(objetivo, DECIMALES, RoundingMode.HALF_UP);
    }

    /** Lo que hay que apartar cada mes para llegar a tiempo; 0 si ya se alcanzó. */
    public BigDecimal aporteMensualRequerido(LocalDate hoy) {
        BigDecimal faltante = objetivo.subtract(aportado).max(BigDecimal.ZERO);
        long meses = Math.max(1, ChronoUnit.MONTHS.between(hoy, fechaObjetivo));
        return faltante.divide(BigDecimal.valueOf(meses), DECIMALES, RoundingMode.UP);
    }

    /** Estado a la fecha indicada. Cumplir el objetivo prevalece sobre la fecha vencida. */
    public EstadoDeMeta estado(LocalDate hoy) {
        if (cancelada) {
            return EstadoDeMeta.CANCELADA;
        }
        if (aportado.compareTo(objetivo) >= 0) {
            return EstadoDeMeta.CUMPLIDA;
        }
        return hoy.isAfter(fechaObjetivo) ? EstadoDeMeta.VENCIDA : EstadoDeMeta.ACTIVA;
    }
}
