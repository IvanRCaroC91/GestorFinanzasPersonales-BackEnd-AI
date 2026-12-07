package com.smartkash.finanzas.sugerencias.aplicacion;

import com.smartkash.finanzas.sugerencias.dominio.CategoriaCandidata;
import com.smartkash.finanzas.sugerencias.dominio.ConsultaDeSugerencia;
import com.smartkash.finanzas.sugerencias.dominio.ElementoAClasificar;
import com.smartkash.finanzas.sugerencias.dominio.LoteDeSugerenciasInvalido;
import com.smartkash.finanzas.sugerencias.dominio.MotivoDeSugerencia;
import com.smartkash.finanzas.sugerencias.dominio.OrdenDeClasificacion;
import com.smartkash.finanzas.sugerencias.dominio.RespuestaDelProveedor;
import com.smartkash.finanzas.sugerencias.dominio.SolicitudAlProveedor;
import com.smartkash.finanzas.sugerencias.dominio.Sugerencia;
import com.smartkash.finanzas.sugerencias.dominio.SugerenciaDeElemento;
import com.smartkash.finanzas.sugerencias.dominio.TipoDeMovimiento;
import com.smartkash.finanzas.sugerencias.puertos.CatalogoDeCategorias;
import com.smartkash.finanzas.sugerencias.puertos.ConsultaDeConsentimiento;
import com.smartkash.finanzas.sugerencias.puertos.CuotaDeIa;
import com.smartkash.finanzas.sugerencias.puertos.ProveedorDeSugerencias;
import com.smartkash.finanzas.sugerencias.puertos.ReglasDeComercio;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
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
 * Caso de uso: sugerir la categoría de uno o varios movimientos. Es una consulta de solo lectura:
 * no guarda nada salvo el contador de la cuota de IA.
 *
 * <p>Para cada elemento aplica el {@link OrdenDeClasificacion}. Los que no resuelve una regla
 * pasan a la IA solo si el usuario dio su consentimiento y en la cantidad que permita su cuota
 * diaria, por orden de llegada. Las llamadas al proveedor van en paralelo y comparten un tiempo
 * máximo de espera; si el proveedor falla o tarda, el elemento queda sin sugerencia y la petición
 * responde con normalidad.</p>
 */
public final class SugerirCategorias {

    /** Máximo de elementos por lote. */
    public static final int MAXIMO_POR_LOTE = 50;

    /** Zona horaria en la que se cuenta el día de la cuota. */
    public static final ZoneId ZONA_DE_LA_CUOTA = ZoneId.of("America/Bogota");

    private final CatalogoDeCategorias catalogo;
    private final ReglasDeComercio reglas;
    private final ConsultaDeConsentimiento consentimiento;
    private final CuotaDeIa cuota;
    private final ProveedorDeSugerencias proveedor;
    private final LimitesDeIa limites;
    private final Clock reloj;

    /**
     * Crea el caso de uso con sus puertos.
     *
     * @param catalogo       categorías candidatas del usuario
     * @param reglas         categoría por defecto de los comercios del usuario
     * @param consentimiento autorización de uso de IA
     * @param cuota          contador diario de solicitudes a la IA
     * @param proveedor      proveedor de IA
     * @param limites        cuota diaria y tiempo máximo de espera
     * @param reloj          reloj con el que se calcula el día de la cuota
     */
    public SugerirCategorias(CatalogoDeCategorias catalogo, ReglasDeComercio reglas,
                             ConsultaDeConsentimiento consentimiento, CuotaDeIa cuota,
                             ProveedorDeSugerencias proveedor, LimitesDeIa limites, Clock reloj) {
        this.catalogo = Objects.requireNonNull(catalogo);
        this.reglas = Objects.requireNonNull(reglas);
        this.consentimiento = Objects.requireNonNull(consentimiento);
        this.cuota = Objects.requireNonNull(cuota);
        this.proveedor = Objects.requireNonNull(proveedor);
        this.limites = Objects.requireNonNull(limites);
        this.reloj = Objects.requireNonNull(reloj);
    }

    /**
     * Sugiere la categoría de un movimiento.
     *
     * @param usuarioId propietario, tomado del token
     * @param consulta  datos del movimiento
     * @return la sugerencia; sin categoría si no hay regla, consentimiento, cuota o respuesta válida
     */
    public Sugerencia sugerir(UUID usuarioId, ConsultaDeSugerencia consulta) {
        Objects.requireNonNull(consulta, "La consulta es obligatoria");
        return clasificar(usuarioId, List.of(consulta)).getFirst();
    }

    /**
     * Sugiere la categoría de varios elementos, por ejemplo las líneas de una factura.
     *
     * @param usuarioId propietario, tomado del token
     * @param elementos entre 1 y {@value #MAXIMO_POR_LOTE} elementos
     * @return un resultado por elemento, en el mismo orden y con la misma clave
     * @throws LoteDeSugerenciasInvalido si el lote está vacío o tiene más de {@value #MAXIMO_POR_LOTE}
     */
    public List<SugerenciaDeElemento> sugerirEnLote(UUID usuarioId, List<ElementoAClasificar> elementos) {
        Objects.requireNonNull(elementos, "Los elementos son obligatorios");
        if (elementos.isEmpty() || elementos.size() > MAXIMO_POR_LOTE) {
            throw new LoteDeSugerenciasInvalido(
                    "El lote debe tener entre 1 y " + MAXIMO_POR_LOTE + " elementos");
        }
        List<Sugerencia> sugerencias = clasificar(usuarioId,
                elementos.stream().map(ElementoAClasificar::consulta).toList());
        List<SugerenciaDeElemento> resultados = new ArrayList<>(elementos.size());
        for (int i = 0; i < elementos.size(); i++) {
            resultados.add(new SugerenciaDeElemento(elementos.get(i).clave(), sugerencias.get(i)));
        }
        return resultados;
    }

    private List<Sugerencia> clasificar(UUID usuarioId, List<ConsultaDeSugerencia> consultas) {
        Objects.requireNonNull(usuarioId, "El usuario es obligatorio");
        Sugerencia[] resultados = new Sugerencia[consultas.size()];
        List<List<CategoriaCandidata>> candidatasDe = candidatasPorElemento(usuarioId, consultas);

        // Paso 1: reglas. Lo que queda pendiente, en orden de llegada, es lo que necesita la IA.
        Map<String, Optional<UUID>> reglasLeidas = new HashMap<>();
        List<Integer> pendientes = new ArrayList<>();
        for (int i = 0; i < consultas.size(); i++) {
            String comercio = consultas.get(i).comercio();
            Optional<UUID> regla = comercio == null ? Optional.empty()
                    : reglasLeidas.computeIfAbsent(comercio.toLowerCase(Locale.ROOT),
                            clave -> reglas.categoriaPorDefecto(usuarioId, comercio));
            Optional<Sugerencia> resuelta = OrdenDeClasificacion.resolverSinIa(regla, candidatasDe.get(i));
            if (resuelta.isPresent()) {
                resultados[i] = resuelta.get();
            } else {
                pendientes.add(i);
            }
        }
        if (pendientes.isEmpty()) {
            return List.of(resultados);
        }

        // Paso 3: la IA, primero el consentimiento y después la cuota.
        if (!tieneConsentimiento(usuarioId)) {
            pendientes.forEach(i -> resultados[i] = Sugerencia.ninguna(MotivoDeSugerencia.SIN_CONSENTIMIENTO));
            return List.of(resultados);
        }
        int concedidas = Math.clamp(
                cuota.reservar(usuarioId, hoy(), pendientes.size(), limites.sugerenciasDiarias()),
                0, pendientes.size());
        List<Integer> conCuota = pendientes.subList(0, concedidas);
        pendientes.subList(concedidas, pendientes.size())
                .forEach(i -> resultados[i] = Sugerencia.ninguna(MotivoDeSugerencia.CUOTA_AGOTADA));

        consultarProveedor(consultas, candidatasDe, conCuota, resultados);
        return List.of(resultados);
    }

    /** Lee las candidatas una sola vez por tipo, aunque el lote tenga muchos elementos. */
    private List<List<CategoriaCandidata>> candidatasPorElemento(UUID usuarioId,
                                                                List<ConsultaDeSugerencia> consultas) {
        Map<TipoDeMovimiento, List<CategoriaCandidata>> porTipo = new EnumMap<>(TipoDeMovimiento.class);
        return consultas.stream()
                .map(consulta -> porTipo.computeIfAbsent(consulta.tipo(),
                        tipo -> List.copyOf(catalogo.candidatas(usuarioId, tipo))))
                .toList();
    }

    /** Si el servicio de consentimientos no responde, se actúa como si no hubiera consentimiento. */
    private boolean tieneConsentimiento(UUID usuarioId) {
        try {
            return consentimiento.usoDeIaAutorizado(usuarioId);
        } catch (RuntimeException error) {
            return false;
        }
    }

    /**
     * Llama al proveedor por cada elemento con cuota, cada uno en su propio hilo virtual, y espera
     * como mucho el tiempo máximo para el conjunto. Lo que falla o no llega a tiempo se cancela y
     * queda sin sugerencia.
     */
    private void consultarProveedor(List<ConsultaDeSugerencia> consultas,
                                    List<List<CategoriaCandidata>> candidatasDe,
                                    List<Integer> indices, Sugerencia[] resultados) {
        if (indices.isEmpty()) {
            return;
        }
        ExecutorService hilos = Executors.newVirtualThreadPerTaskExecutor();
        try {
            List<Future<Optional<RespuestaDelProveedor>>> respuestas = new ArrayList<>(indices.size());
            for (int i : indices) {
                SolicitudAlProveedor solicitud = SolicitudAlProveedor.minimizar(consultas.get(i), candidatasDe.get(i));
                respuestas.add(hilos.submit(() -> proveedor.sugerir(solicitud)));
            }
            long fin = System.nanoTime() + limites.tiempoMaximo().toNanos();
            for (int n = 0; n < indices.size(); n++) {
                int i = indices.get(n);
                resultados[i] = esperar(respuestas.get(n), fin, candidatasDe.get(i));
            }
        } finally {
            hilos.shutdownNow();
        }
    }

    /**
     * Espera la respuesta hasta el instante {@code fin} y la convierte en sugerencia.
     *
     * @return la sugerencia de IA, o ninguna si el proveedor no encontró nada, respondió algo no
     *         válido, falló, no llegó a tiempo o el hilo fue interrumpido
     */
    private static Sugerencia esperar(Future<Optional<RespuestaDelProveedor>> futuro, long fin,
                                      List<CategoriaCandidata> candidatas) {
        try {
            Optional<RespuestaDelProveedor> respuesta =
                    futuro.get(Math.max(0, fin - System.nanoTime()), TimeUnit.NANOSECONDS);
            return OrdenDeClasificacion.interpretar(respuesta == null ? Optional.empty() : respuesta, candidatas);
        } catch (ExecutionException | TimeoutException error) {
            futuro.cancel(true);
            return Sugerencia.ninguna(MotivoDeSugerencia.FALLO_DEL_PROVEEDOR);
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
            futuro.cancel(true);
            return Sugerencia.ninguna(MotivoDeSugerencia.FALLO_DEL_PROVEEDOR);
        }
    }

    private LocalDate hoy() {
        return LocalDate.now(reloj.withZone(ZONA_DE_LA_CUOTA));
    }
}
