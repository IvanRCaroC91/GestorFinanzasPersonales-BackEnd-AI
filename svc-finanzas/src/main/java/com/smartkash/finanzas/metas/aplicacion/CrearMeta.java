package com.smartkash.finanzas.metas.aplicacion;

import com.smartkash.finanzas.metas.dominio.Meta;
import com.smartkash.finanzas.metas.dominio.ReglaDeMetaIncumplida;
import com.smartkash.finanzas.metas.dominio.SituacionDeMeta;
import com.smartkash.finanzas.metas.puertos.RepositorioMetas;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

/** Caso de uso: crear una meta de ahorro con nombre, objetivo y fecha objetivo. */
public class CrearMeta {

    private final RepositorioMetas metas;
    private final Clock reloj;

    public CrearMeta(RepositorioMetas metas, Clock reloj) {
        this.metas = Objects.requireNonNull(metas, "El repositorio de metas es obligatorio");
        this.reloj = Objects.requireNonNull(reloj, "El reloj es obligatorio");
    }

    /**
     * Crea la meta sin aportes y la devuelve con su aporte mensual requerido.
     *
     * @throws ReglaDeMetaIncumplida si la fecha objetivo ya pasó
     */
    public SituacionDeMeta crear(UUID usuarioId, String nombre, BigDecimal objetivo, LocalDate fechaObjetivo) {
        Objects.requireNonNull(usuarioId, "El usuario es obligatorio");
        LocalDate hoy = LocalDate.now(reloj.withZone(Meta.ZONA_CONTABLE));
        Meta meta = Meta.nueva(UUID.randomUUID(), nombre, objetivo, fechaObjetivo, hoy);
        SituacionDeMeta situacion = SituacionDeMeta.de(meta, hoy);
        metas.crear(usuarioId, meta, situacion.estado());
        return situacion;
    }
}
