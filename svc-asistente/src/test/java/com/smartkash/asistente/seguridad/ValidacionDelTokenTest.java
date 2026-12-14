package com.smartkash.asistente.seguridad;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.smartkash.asistente.TokensDePrueba;
import com.smartkash.asistente.PruebaConContenedores;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.stream.Stream;

import static com.nimbusds.jose.JWSAlgorithm.RS256;
import static com.smartkash.asistente.TokensDePrueba.datosValidos;
import static com.smartkash.asistente.TokensDePrueba.firmar;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;

/**
 * Comprueba la validación del token por HTTP, con tokens firmados y claves públicas descargadas de
 * un servidor local que hace de servicio de identidad.
 *
 * <p>Cada token rechazado difiere del correcto en un solo dato, de modo que ese dato es la causa
 * del rechazo.</p>
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ValidacionDelTokenTest extends PruebaConContenedores {

    private static final String RUTA_INEXISTENTE = "/api/v1/ruta-inexistente";

    private static final RSAKey CLAVE = TokensDePrueba.claveNueva();
    private static final HttpServer SERVIDOR_DE_CLAVES = servidorDeClaves();

    private final HttpClient cliente = HttpClient.newHttpClient();

    @LocalServerPort
    private int puerto;

    @DynamicPropertySource
    static void direccionDeLasClaves(DynamicPropertyRegistry registro) {
        registro.add("asistente.seguridad.jwks-uri", () -> "http://localhost:"
                + SERVIDOR_DE_CLAVES.getAddress().getPort() + "/.well-known/jwks.json");
    }

    @AfterAll
    static void apagarServidorDeClaves() {
        SERVIDOR_DE_CLAVES.stop(0);
    }

    /** Un token correcto supera la seguridad: la ruta no existe y por eso la respuesta es 404. */
    @Test
    void un_token_correcto_supera_la_seguridad() throws Exception {
        HttpResponse<String> respuesta = pedir(firmar(CLAVE, RS256, datosValidos().build()));

        assertThat(respuesta.statusCode()).isEqualTo(404);
        assertThat(respuesta.headers().firstValue("Content-Type")).hasValueSatisfying(
                tipo -> assertThat(tipo).startsWith("application/problem+json"));
    }

    /** Sin token, la respuesta es el 401 estándar. */
    @Test
    void sin_token_responde_401() throws Exception {
        comprobarRechazo(pedir(null));
    }

    /**
     * Un token que incumple una sola regla recibe el mismo 401 que quien no envía token.
     *
     * @param token el token estropeado
     */
    @ParameterizedTest
    @MethodSource("tokensNoValidos")
    void un_token_no_valido_responde_401(String token) throws Exception {
        comprobarRechazo(pedir(token));
    }

    static Stream<Arguments> tokensNoValidos() {
        Instant ahora = Instant.now();
        return Stream.of(
                argumentSet("caducado", firmar(CLAVE, RS256, datosValidos()
                        .issueTime(Date.from(ahora.minusSeconds(1020)))
                        .expirationTime(Date.from(ahora.minusSeconds(120))).build())),
                argumentSet("sin caducidad", firmar(CLAVE, RS256, datosValidos()
                        .expirationTime(null).build())),
                argumentSet("de otro emisor", firmar(CLAVE, RS256, datosValidos()
                        .issuer("https://otro-emisor.invalid").build())),
                argumentSet("de otro destinatario", firmar(CLAVE, RS256, datosValidos()
                        .audience("otra-aplicacion").build())),
                argumentSet("firmado con otra clave", firmar(TokensDePrueba.claveNueva(), RS256,
                        datosValidos().build())),
                argumentSet("firmado con otro algoritmo", firmar(CLAVE, JWSAlgorithm.RS512,
                        datosValidos().build())));
    }

    // ---------- Ayudas ----------

    private static void comprobarRechazo(HttpResponse<String> respuesta) {
        assertThat(respuesta.statusCode()).isEqualTo(401);
        // Solo "Bearer": el motivo del rechazo no se revela.
        assertThat(respuesta.headers().firstValue("WWW-Authenticate")).hasValue("Bearer");
        assertThat(respuesta.headers().firstValue("Content-Type")).hasValueSatisfying(
                tipo -> assertThat(tipo).startsWith("application/problem+json"));
        assertThat(respuesta.body()).contains("/problemas/no-autenticado", "\"status\":401");
    }

    private HttpResponse<String> pedir(String token) throws Exception {
        HttpRequest.Builder peticion = HttpRequest.newBuilder(
                URI.create("http://localhost:" + puerto + RUTA_INEXISTENTE));
        if (token != null) {
            peticion.header("Authorization", "Bearer " + token);
        }
        return cliente.send(peticion.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    /* Publica solo la parte pública de la clave. El puerto 0 pide al sistema uno libre. */
    private static HttpServer servidorDeClaves() {
        try {
            HttpServer servidor = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
            byte[] jwks = new JWKSet(CLAVE.toPublicJWK()).toString().getBytes(StandardCharsets.UTF_8);
            servidor.createContext("/.well-known/jwks.json", intercambio -> {
                intercambio.getResponseHeaders().add("Content-Type", "application/json");
                intercambio.sendResponseHeaders(200, jwks.length);
                try (OutputStream salida = intercambio.getResponseBody()) {
                    salida.write(jwks);
                }
            });
            servidor.start();
            return servidor;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
