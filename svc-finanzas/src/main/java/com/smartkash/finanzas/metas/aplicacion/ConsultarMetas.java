package com.smartkash.finanzas.metas.aplicacion;

import com.smartkash.finanzas.metas.dominio.Meta;
import com.smartkash.finanzas.metas.dominio.SituacionDeMeta;
import com.smartkash.finanzas.metas.puertos.RepositorioMetas;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/** Caso de uso: ver mis metas con su progreso, su estado y el aporte mensual que falta. */
public class ConsultarMetas {

    private final RepositorioMetas metas;
    private final Clock reloj;

    public ConsultarMetas(RepositorioMetas metas, Clock reloj) {
        this.metas = Objects.requireNonNull(metas, "El repositorio de metas es obligatorio");
        this.reloj = Objects.requireNonNull(reloj, "El reloj es obligatorio");
    }

    /** Devuelve las metas del usuario calculadas al día de hoy. */
    public List<SituacionDeMeta> consultar(UUID usuarioId) {
        Objects.requireNonNull(usuarioId, "El usuario es obligatorio");
        LocalDate hoy = LocalDate.now(reloj.withZone(Meta.ZONA_CONTABLE));
        return metas.listar(usuarioId).stream().map(meta -> SituacionDeMeta.de(meta, hoy)).toList();
    }
}
