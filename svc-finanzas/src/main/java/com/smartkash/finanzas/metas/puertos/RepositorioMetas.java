package com.smartkash.finanzas.metas.puertos;

import com.smartkash.finanzas.metas.dominio.Aporte;
import com.smartkash.finanzas.metas.dominio.EstadoDeMeta;
import com.smartkash.finanzas.metas.dominio.Meta;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Almacén de las metas de ahorro y sus aportes. Todas las operaciones se limitan al usuario
 * indicado: una meta de otro usuario se comporta como si no existiera.
 */
public interface RepositorioMetas {

    /** Metas del usuario con lo aportado neto, de la fecha objetivo más próxima a la más lejana. */
    List<Meta> listar(UUID usuarioId);

    /** Guarda una meta nueva con su estado inicial. */
    void crear(UUID usuarioId, Meta meta, EstadoDeMeta estado);

    /**
     * Lee la meta y la bloquea hasta el final de la transacción en curso, para que nadie más
     * registre aportes en ella mientras tanto. Debe llamarse dentro de una transacción.
     */
    Optional<Meta> bloquear(UUID usuarioId, UUID metaId);

    /** Guarda el aporte o retiro y deja la meta en el estado indicado. */
    void registrarAporte(UUID usuarioId, UUID metaId, Aporte aporte, EstadoDeMeta estado);
}
