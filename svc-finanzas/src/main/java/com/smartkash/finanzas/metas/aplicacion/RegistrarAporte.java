package com.smartkash.finanzas.metas.aplicacion;

import com.smartkash.finanzas.metas.dominio.Aporte;
import com.smartkash.finanzas.metas.dominio.Meta;
import com.smartkash.finanzas.metas.dominio.MetaNoEncontrada;
import com.smartkash.finanzas.metas.dominio.ReglaDeMetaIncumplida;
import com.smartkash.finanzas.metas.dominio.SituacionDeMeta;
import com.smartkash.finanzas.metas.puertos.RegistroDeIdempotencia;
import com.smartkash.finanzas.metas.puertos.RepositorioMetas;
import com.smartkash.finanzas.metas.puertos.Transacciones;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Caso de uso: registrar un aporte o un retiro en una meta y devolverla recalculada.
 *
 * <p>Todo ocurre en una transacción que empieza bloqueando la meta. Así, dos solicitudes
 * simultáneas sobre la misma meta se atienden una detrás de otra: un retiro siempre ve lo
 * aportado real, y un reintento con la misma clave ve la respuesta que dejó el primero.</p>
 *
 * <p>La clave de idempotencia es opcional. Si llega y ya se usó en esta meta con el mismo
 * contenido, se devuelve la respuesta guardada sin registrar nada; si se usó con otro contenido,
 * se rechaza.</p>
 */
public class RegistrarAporte {

    /** Prefijo de la operación protegida; se completa con la meta. */
    private static final String AMBITO = "aportes-meta:";

    private final RepositorioMetas metas;
    private final RegistroDeIdempotencia idempotencia;
    private final Transacciones transacciones;
    private final Clock reloj;

    public RegistrarAporte(RepositorioMetas metas, RegistroDeIdempotencia idempotencia, Transacciones transacciones,
                           Clock reloj) {
        this.metas = Objects.requireNonNull(metas, "El repositorio de metas es obligatorio");
        this.idempotencia = Objects.requireNonNull(idempotencia, "El registro de idempotencia es obligatorio");
        this.transacciones = Objects.requireNonNull(transacciones, "Las transacciones son obligatorias");
        this.reloj = Objects.requireNonNull(reloj, "El reloj es obligatorio");
    }

    /**
     * @param clave clave de idempotencia enviada por el cliente; {@code null} si no envió ninguna
     * @throws MetaNoEncontrada                si la meta no existe o es de otro usuario
     * @throws ReglaDeMetaIncumplida           si la fecha es futura o el retiro supera lo aportado
     * @throws ClaveDeIdempotenciaReutilizada si la clave ya se usó en esta meta con otro contenido
     */
    public SituacionDeMeta registrar(UUID usuarioId, UUID metaId, Aporte aporte, String clave) {
        Objects.requireNonNull(usuarioId, "El usuario es obligatorio");
        Objects.requireNonNull(metaId, "La meta es obligatoria");
        Objects.requireNonNull(aporte, "El aporte es obligatorio");
        LocalDate hoy = LocalDate.now(reloj.withZone(Meta.ZONA_CONTABLE));
        String ambito = AMBITO + metaId;

        return transacciones.ejecutar(() -> {
            Meta meta = metas.bloquear(usuarioId, metaId).orElseThrow(MetaNoEncontrada::new);

            if (clave != null) {
                Optional<RegistroDeIdempotencia.RespuestaGuardada> previa = idempotencia.buscar(ambito, clave);
                if (previa.isPresent()) {
                    if (!previa.get().huella().equals(aporte.huella())) {
                        throw new ClaveDeIdempotenciaReutilizada();
                    }
                    return previa.get().respuesta();
                }
            }

            SituacionDeMeta situacion = SituacionDeMeta.de(meta.con(aporte, hoy), hoy);
            metas.registrarAporte(usuarioId, metaId, aporte, situacion.estado());
            if (clave != null) {
                idempotencia.guardar(ambito, clave, usuarioId, aporte.huella(), situacion);
            }
            return situacion;
        });
    }
}
