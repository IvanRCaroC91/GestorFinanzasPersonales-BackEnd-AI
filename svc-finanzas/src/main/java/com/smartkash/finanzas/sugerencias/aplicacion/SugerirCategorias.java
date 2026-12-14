package com.smartkash.finanzas.sugerencias.aplicacion;

import com.smartkash.finanzas.sugerencias.dominio.CategoriaCandidata;
import com.smartkash.finanzas.sugerencias.dominio.ConsultaDeSugerencia;
import com.smartkash.finanzas.sugerencias.dominio.ElementoAClasificar;
import com.smartkash.finanzas.sugerencias.dominio.LoteDeSugerenciasInvalido;
import com.smartkash.finanzas.sugerencias.dominio.MotivoDeSugerencia;
import com.smartkash.finanzas.sugerencias.dominio.OrdenDeClasificacion;
import com.smartkash.finanzas.sugerencias.dominio.RespuestaDelProveedor;
import com.smartkash.finanzas.sugerencias.dominio.Sugerencia;
import com.smartkash.finanzas.sugerencias.dominio.SugerenciaDeElemento;
import com.smartkash.finanzas.sugerencias.dominio.TipoDeMovimiento;
import com.smartkash.finanzas.sugerencias.puertos.CatalogoDeCategorias;
import com.smartkash.finanzas.sugerencias.puertos.ClasificadorDeIa;
import com.smartkash.finanzas.sugerencias.puertos.ReglasDeComercio;

import java.time.Duration;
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
import java.util.function.Supplier;

/**
 * Caso de uso: sugerir la categoría de uno o varios movimientos. Es una consulta de solo lectura.
 *
 * <p>Para cada elemento aplica el {@link OrdenDeClasificacion}: primero la regla por comercio del
 * usuario; los que quedan pendientes se envían al servicio de asistente en paralelo, reenviando el
 * token capturado en el hilo de la petición y compartiendo un tiempo máximo para el conjunto. Si
 * el asistente falla, tarda o devuelve una categoría ajena, el elemento queda con origen
 * {@code NINGUNA} y la petición responde con normalidad.</p>
 */
public final class SugerirCategorias {

    /** Máximo de elementos por lote. */
    public static final int MAXIMO_POR_LOTE = 50;

    private final CatalogoDeCategorias catalogo;
    private final ReglasDeComercio reglas;
    private final ClasificadorDeIa clasificador;
    private final Supplier<String> tokenDelUsuario;
    private final Duration tiempoMaximo;

    /**
     * Crea el caso de uso con sus puertos.
     *
     * @param catalogo        categorías candidatas del usuario
     * @param reglas          categoría por defecto de los comercios del usuario
     * @param clasificador    cliente del servicio de asistente
     * @param tokenDelUsuario da el token de la petición en curso desde el hilo principal
     * @param tiempoMaximo    espera máxima total por las llamadas al asistente en una petición
     */
    public SugerirCategorias(CatalogoDeCategorias catalogo, ReglasDeComercio reglas,
                             ClasificadorDeIa clasificador, Supplier<String> tokenDelUsuario,
                             Duration tiempoMaximo) {
        this.catalogo = Objects.requireNonNull(catalogo);
        this.reglas = Objects.requireNonNull(reglas);
        this.clasificador = Objects.requireNonNull(clasificador);
        this.tokenDelUsuario = Objects.requireNonNull(tokenDelUsuario);
        this.tiempoMaximo = Objects.requireNonNull(tiempoMaximo);
        if (tiempoMaximo.isNegative() || tiempoMaximo.isZero()) {
            throw new IllegalArgumentException("El tiempo máximo debe ser positivo");
        }
    }

    /**
     * Sugiere la categoría de un movimiento.
     *
     * @param usuarioId propietario, tomado del token
     * @param consulta  datos del movimiento
     * @return la sugerencia; sin categoría si no hay regla ni respuesta válida del asistente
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

        // El token se lee en el hilo de la petición porque SecurityContextHolder no se propaga a hilos virtuales.
        String token = tokenDelUsuario.get();
        consultarAsistente(consultas, candidatasDe, pendientes, token, resultados);
        return List.of(resultados);
    }

    private List<List<CategoriaCandidata>> candidatasPorElemento(UUID usuarioId,
                                                                List<ConsultaDeSugerencia> consultas) {
        Map<TipoDeMovimiento, List<CategoriaCandidata>> porTipo = new EnumMap<>(TipoDeMovimiento.class);
        return consultas.stream()
                .map(consulta -> porTipo.computeIfAbsent(consulta.tipo(),
                        tipo -> List.copyOf(catalogo.candidatas(usuarioId, tipo))))
                .toList();
    }

    private void consultarAsistente(List<ConsultaDeSugerencia> consultas,
                                    List<List<CategoriaCandidata>> candidatasDe,
                                    List<Integer> indices, String token, Sugerencia[] resultados) {
        ExecutorService hilos = Executors.newVirtualThreadPerTaskExecutor();
        try {
            List<Future<Optional<RespuestaDelProveedor>>> respuestas = new ArrayList<>(indices.size());
            for (int i : indices) {
                ConsultaDeSugerencia consulta = consultas.get(i);
                List<CategoriaCandidata> candidatas = candidatasDe.get(i);
                respuestas.add(hilos.submit(() -> clasificador.clasificar(consulta, candidatas, token)));
            }
            long fin = System.nanoTime() + tiempoMaximo.toNanos();
            for (int n = 0; n < indices.size(); n++) {
                int i = indices.get(n);
                resultados[i] = esperar(respuestas.get(n), fin, candidatasDe.get(i));
            }
        } finally {
            hilos.shutdownNow();
        }
    }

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
}
