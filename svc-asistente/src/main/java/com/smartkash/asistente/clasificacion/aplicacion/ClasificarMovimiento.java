package com.smartkash.asistente.clasificacion.aplicacion;

import com.smartkash.asistente.clasificacion.dominio.ConsultaDeClasificacion;
import com.smartkash.asistente.clasificacion.dominio.MotivoDeClasificacion;
import com.smartkash.asistente.clasificacion.dominio.RespuestaDelProveedor;
import com.smartkash.asistente.clasificacion.dominio.ResultadoDeClasificacion;
import com.smartkash.asistente.clasificacion.dominio.SolicitudAlProveedor;
import com.smartkash.asistente.clasificacion.puertos.ConsultaDeConsentimiento;
import com.smartkash.asistente.clasificacion.puertos.CuotaDeIa;
import com.smartkash.asistente.clasificacion.puertos.ProveedorDeClasificacion;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Caso de uso: clasificar un movimiento entre las categorías candidatas del usuario usando IA.
 *
 * <p>Orden: si no hay candidatas responde {@code NINGUNA}; después exige consentimiento de IA y
 * reserva una unidad de la cuota diaria para la función {@value #FUNCION_SUGERENCIA}. Si supera
 * ambos controles, minimiza y depura la carga y llama al proveedor con un tiempo máximo; ante
 * cualquier fallo, demora o categoría ajena, responde {@code NINGUNA}.</p>
 */
public final class ClasificarMovimiento {

    /** Nombre de la función registrado en la tabla {@code uso_diario}. */
    public static final String FUNCION_SUGERENCIA = "SUGERENCIA";

    /** Zona horaria en la que se reinicia la cuota diaria. */
    public static final ZoneId ZONA_DE_LA_CUOTA = ZoneId.of("America/Bogota");

    private final ConsultaDeConsentimiento consentimiento;
    private final CuotaDeIa cuota;
    private final ProveedorDeClasificacion proveedor;
    private final LimitesDeIa limites;
    private final Clock reloj;

    /**
     * Crea el caso de uso con sus puertos.
     *
     * @param consentimiento autorización de uso de IA
     * @param cuota          contador diario en persistencia
     * @param proveedor      proveedor de IA que clasifica
     * @param limites        cuota diaria y espera máxima
     * @param reloj          reloj con el que se determina el día de la cuota
     */
    public ClasificarMovimiento(ConsultaDeConsentimiento consentimiento, CuotaDeIa cuota,
                                ProveedorDeClasificacion proveedor, LimitesDeIa limites, Clock reloj) {
        this.consentimiento = Objects.requireNonNull(consentimiento);
        this.cuota = Objects.requireNonNull(cuota);
        this.proveedor = Objects.requireNonNull(proveedor);
        this.limites = Objects.requireNonNull(limites);
        this.reloj = Objects.requireNonNull(reloj);
    }

    /**
     * Clasifica un movimiento para un usuario.
     *
     * @param usuarioId propietario, tomado del token
     * @param consulta  datos del movimiento y categorías candidatas
     * @return resultado con origen {@code IA} o {@code NINGUNA}
     */
    public ResultadoDeClasificacion clasificar(UUID usuarioId, ConsultaDeClasificacion consulta) {
        Objects.requireNonNull(usuarioId, "El usuario es obligatorio");
        Objects.requireNonNull(consulta, "La consulta es obligatoria");
        if (consulta.categorias().isEmpty()) {
            return ResultadoDeClasificacion.ninguna(MotivoDeClasificacion.SIN_CANDIDATAS);
        }
        if (!tieneConsentimiento(usuarioId)) {
            return ResultadoDeClasificacion.ninguna(MotivoDeClasificacion.SIN_CONSENTIMIENTO);
        }
        int concedidas = cuota.reservar(usuarioId, hoy(), FUNCION_SUGERENCIA, 1, limites.sugerenciasDiarias());
        if (concedidas < 1) {
            return ResultadoDeClasificacion.ninguna(MotivoDeClasificacion.CUOTA_AGOTADA);
        }
        SolicitudAlProveedor solicitud = SolicitudAlProveedor.minimizar(consulta);
        return consultarProveedor(solicitud, consulta);
    }

    private boolean tieneConsentimiento(UUID usuarioId) {
        try {
            return consentimiento.usoDeIaAutorizado(usuarioId);
        } catch (RuntimeException error) {
            return false;
        }
    }

    private ResultadoDeClasificacion consultarProveedor(SolicitudAlProveedor solicitud,
                                                        ConsultaDeClasificacion consulta) {
        ExecutorService hilo = Executors.newVirtualThreadPerTaskExecutor();
        Future<Optional<RespuestaDelProveedor>> futuro = hilo.submit(() -> proveedor.clasificar(solicitud));
        try {
            Optional<RespuestaDelProveedor> respuesta =
                    futuro.get(limites.tiempoMaximo().toMillis(), TimeUnit.MILLISECONDS);
            return ResultadoDeClasificacion.interpretar(
                    respuesta == null ? Optional.empty() : respuesta, consulta.categorias());
        } catch (ExecutionException | TimeoutException error) {
            futuro.cancel(true);
            return ResultadoDeClasificacion.ninguna(MotivoDeClasificacion.FALLO_DEL_PROVEEDOR);
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
            futuro.cancel(true);
            return ResultadoDeClasificacion.ninguna(MotivoDeClasificacion.FALLO_DEL_PROVEEDOR);
        } finally {
            hilo.shutdownNow();
        }
    }

    private LocalDate hoy() {
        return LocalDate.now(reloj.withZone(ZONA_DE_LA_CUOTA));
    }
}
