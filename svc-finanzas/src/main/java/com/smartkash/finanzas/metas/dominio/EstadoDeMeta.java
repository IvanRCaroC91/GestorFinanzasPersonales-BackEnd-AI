package com.smartkash.finanzas.metas.dominio;

/**
 * Situación de una meta de ahorro.
 *
 * <ul>
 *   <li>{@code ACTIVA}: en curso, aún no se reúne el objetivo.</li>
 *   <li>{@code CUMPLIDA}: lo aportado alcanza el objetivo.</li>
 *   <li>{@code VENCIDA}: pasó la fecha objetivo sin reunir el objetivo.</li>
 *   <li>{@code CANCELADA}: la persona la abandonó; no admite más aportes.</li>
 * </ul>
 */
public enum EstadoDeMeta {
    ACTIVA,
    CUMPLIDA,
    VENCIDA,
    CANCELADA
}
