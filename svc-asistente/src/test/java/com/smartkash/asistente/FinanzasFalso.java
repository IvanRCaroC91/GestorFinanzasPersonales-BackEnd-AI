package com.smartkash.asistente;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * Servidor HTTP que se hace pasar por el servicio de finanzas. Publica la evolución y la
 * distribución con todos los campos de las respuestas reales y entrega a cada token solo los datos
 * cargados para él. También puede responder con errores o tardar demasiado.
 */
public final class FinanzasFalso implements AutoCloseable {

    /** Una petición recibida: ruta con sus parámetros y cabecera {@code Authorization}. */
    public record Peticion(String ruta, String autorizacion) {
    }

    private record Ingreso(String token, YearMonth mes, BigDecimal total) {
    }

    private record Gasto(String token, YearMonth mes, UUID categoria, String nombre, BigDecimal total) {
    }

    private record Fija(int estado, String cuerpo) {
    }

    private static final String EVOLUCION = "/api/v1/dashboard/evolucion";
    private static final String DISTRIBUCION = "/api/v1/dashboard/distribucion";
    private static final int MESES = 12;
    private static final int DEMORA_EN_MILISEGUNDOS = 5_000;

    private final HttpServer servidor;
    private final ExecutorService hilos = Executors.newVirtualThreadPerTaskExecutor();
    private final List<Peticion> peticiones = new CopyOnWriteArrayList<>();
    private final List<Ingreso> ingresos = new CopyOnWriteArrayList<>();
    private final List<Gasto> gastos = new CopyOnWriteArrayList<>();
    private final Map<String, Fija> fijas = new ConcurrentHashMap<>();
    private volatile boolean lento;

    private FinanzasFalso(HttpServer servidor) {
        this.servidor = servidor;
    }

    /** Arranca el servidor en un puerto libre. */
    public static FinanzasFalso arrancar() {
        try {
            HttpServer servidor = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
            FinanzasFalso falso = new FinanzasFalso(servidor);
            servidor.setExecutor(falso.hilos);
            servidor.createContext("/", falso::atender);
            servidor.start();
            return falso;
        } catch (IOException error) {
            throw new UncheckedIOException(error);
        }
    }

    /** Dirección base, por ejemplo {@code http://localhost:54321}. */
    public String direccion() {
        return "http://localhost:" + servidor.getAddress().getPort();
    }

    /** Olvida los datos, los fallos y las peticiones de la prueba anterior. */
    public void reiniciar() {
        peticiones.clear();
        ingresos.clear();
        gastos.clear();
        fijas.clear();
        lento = false;
    }

    /** Suma un ingreso al mes del dueño del token. */
    public void ingreso(String token, YearMonth mes, String total) {
        ingresos.add(new Ingreso(token, mes, new BigDecimal(total)));
    }

    /** Suma un gasto al mes y a la categoría del dueño del token. */
    public void gasto(String token, YearMonth mes, UUID categoria, String nombre, String total) {
        gastos.add(new Gasto(token, mes, categoria, nombre, new BigDecimal(total)));
    }

    /** Fija la misma respuesta en las dos rutas. */
    public void responderSiempre(int estado, String cuerpo) {
        responderEvolucion(estado, cuerpo);
        responderDistribucion(estado, cuerpo);
    }

    /** Fija la respuesta de la evolución. */
    public void responderEvolucion(int estado, String cuerpo) {
        fijas.put(EVOLUCION, new Fija(estado, cuerpo));
    }

    /** Fija la respuesta de la distribución. */
    public void responderDistribucion(int estado, String cuerpo) {
        fijas.put(DISTRIBUCION, new Fija(estado, cuerpo));
    }

    /** Hace que tarde más que cualquier espera configurada en las pruebas. */
    public void responderLento() {
        lento = true;
    }

    /** Peticiones recibidas, en orden. */
    public List<Peticion> peticiones() {
        return List.copyOf(peticiones);
    }

    @Override
    public void close() {
        servidor.stop(0);
        hilos.shutdownNow();
    }

    private void atender(HttpExchange intercambio) throws IOException {
        String autorizacion = String.valueOf(intercambio.getRequestHeaders().getFirst("Authorization"));
        peticiones.add(new Peticion(intercambio.getRequestURI().toString(), autorizacion));
        if (lento) {
            try {
                Thread.sleep(DEMORA_EN_MILISEGUNDOS);
            } catch (InterruptedException error) {
                Thread.currentThread().interrupt();
            }
        }
        String ruta = intercambio.getRequestURI().getPath();
        Fija respuesta = fijas.get(ruta);
        if (respuesta == null) {
            YearMonth mes = YearMonth.parse(intercambio.getRequestURI().getQuery().replace("mes=", ""));
            String token = autorizacion.replace("Bearer ", "");
            respuesta = new Fija(200, ruta.equals(EVOLUCION) ? evolucion(token, mes) : distribucion(token, mes));
        }
        byte[] cuerpo = respuesta.cuerpo().getBytes(StandardCharsets.UTF_8);
        intercambio.getResponseHeaders().add("Content-Type", "application/json");
        if (respuesta.estado() == 302) {
            intercambio.getResponseHeaders().add("Location", direccion() + "/otro-sitio");
        }
        intercambio.sendResponseHeaders(respuesta.estado(), cuerpo.length == 0 ? -1 : cuerpo.length);
        if (cuerpo.length > 0) {
            intercambio.getResponseBody().write(cuerpo);
        }
        intercambio.close();
    }

    private String evolucion(String token, YearMonth hasta) {
        return IntStream.range(0, MESES).mapToObj(i -> hasta.minusMonths(MESES - 1L - i))
                .map(mes -> "{\"mes\":\"%s\",\"ingresos\":%s,\"gastos\":%s,\"sinRegistros\":false}".formatted(mes,
                        suma(ingresos.stream().filter(i -> i.token().equals(token) && i.mes().equals(mes))
                                .map(Ingreso::total).toList()),
                        suma(gastos.stream().filter(g -> g.token().equals(token) && g.mes().equals(mes))
                                .map(Gasto::total).toList())))
                .collect(Collectors.joining(",", "{\"meses\":[",
                        "],\"variacionMesAnterior\":null,\"variacionPromedio3Meses\":null}"));
    }

    private String distribucion(String token, YearMonth mes) {
        return gastos.stream().filter(g -> g.token().equals(token) && g.mes().equals(mes))
                .map(g -> ("{\"categoriaId\":\"%s\",\"nombre\":\"%s\",\"color\":null,\"icono\":null,\"total\":%s,"
                        + "\"participacion\":100.00,\"numeroMovimientos\":1,\"limite\":null,\"porcentajeUsado\":null}")
                        .formatted(g.categoria(), g.nombre(), g.total().toPlainString()))
                .collect(Collectors.joining(",", "[", "]"));
    }

    private static String suma(List<BigDecimal> importes) {
        return importes.stream().reduce(new BigDecimal("0.00"), BigDecimal::add).toPlainString();
    }
}
