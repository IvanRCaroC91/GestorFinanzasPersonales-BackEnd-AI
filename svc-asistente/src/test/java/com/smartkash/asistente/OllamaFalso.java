package com.smartkash.asistente;

import com.sun.net.httpserver.HttpServer;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Servidor HTTP que se hace pasar por Ollama en las pruebas, sin modelo real. Responde a
 * {@code POST /api/chat} con el texto que fije la prueba y guarda los cuerpos recibidos para
 * comprobar qué salió del servicio.
 *
 * <p>Usa el servidor HTTP que trae el JDK, así que no necesita dependencias.</p>
 */
public final class OllamaFalso implements AutoCloseable {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final HttpServer servidor;
    private final List<String> recibidos = new CopyOnWriteArrayList<>();
    private volatile String contenido = "";

    private OllamaFalso(HttpServer servidor) {
        this.servidor = servidor;
    }

    /** Arranca el servidor en un puerto libre de la máquina. */
    public static OllamaFalso arrancar() {
        try {
            HttpServer servidor = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
            OllamaFalso falso = new OllamaFalso(servidor);
            servidor.createContext("/api/chat", intercambio -> {
                falso.recibidos.add(new String(intercambio.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
                byte[] respuesta = falso.respuestaDeChat().getBytes(StandardCharsets.UTF_8);
                intercambio.getResponseHeaders().add("Content-Type", "application/json");
                intercambio.sendResponseHeaders(200, respuesta.length);
                intercambio.getResponseBody().write(respuesta);
                intercambio.close();
            });
            servidor.start();
            return falso;
        } catch (IOException error) {
            throw new UncheckedIOException(error);
        }
    }

    /** Dirección de un puerto en el que no escucha nadie: simula Ollama apagado. */
    public static String direccionApagada() {
        try (ServerSocket socket = new ServerSocket(0)) {
            return "http://localhost:" + socket.getLocalPort();
        } catch (IOException error) {
            throw new UncheckedIOException(error);
        }
    }

    /** Texto que devolverá el modelo en las próximas respuestas. */
    public void responder(String contenidoDelModelo) {
        this.contenido = contenidoDelModelo;
    }

    /** Dirección base, por ejemplo {@code http://localhost:54321}. */
    public String direccion() {
        return "http://localhost:" + servidor.getAddress().getPort();
    }

    /** Cuerpos JSON recibidos, en orden. */
    public List<String> recibidos() {
        return List.copyOf(recibidos);
    }

    private String respuestaDeChat() {
        return JSON.writeValueAsString(Map.of(
                "model", "qwen2.5:3b",
                "created_at", "2026-12-07T15:00:00Z",
                "message", Map.of("role", "assistant", "content", contenido),
                "done", true,
                "done_reason", "stop"));
    }

    @Override
    public void close() {
        servidor.stop(0);
    }
}
