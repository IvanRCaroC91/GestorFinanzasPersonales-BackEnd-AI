import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

/**
 * Pregunta a un servicio si está sano. Lo ejecuta Docker cada cierto tiempo dentro del contenedor.
 *
 * <p>Por qué existe: lo habitual es preguntar con {@code curl}, pero la imagen no trae ningún
 * programa aparte de Java, para dar menos herramientas a un posible atacante.</p>
 *
 * <p>Cómo responde: con el código de salida del programa, que es lo que mira Docker. 0 significa
 * sano (el servicio contestó 200) y 1, enfermo (otra respuesta, ninguna o demasiado tarde).</p>
 */
public final class ComprobadorDeSalud {

    /** Espera máxima para conectar y para recibir la respuesta. */
    private static final Duration ESPERA_MAXIMA = Duration.ofSeconds(3);

    private ComprobadorDeSalud() {
    }

    /**
     * Hace la pregunta y termina con el código que corresponda.
     *
     * @param argumentos no se usan; la dirección llega en la variable de entorno SALUD_URL
     */
    public static void main(String[] argumentos) {
        System.exit(estaSano(System.getenv("SALUD_URL")) ? 0 : 1);
    }

    private static boolean estaSano(String direccion) {
        try (HttpClient cliente = HttpClient.newBuilder().connectTimeout(ESPERA_MAXIMA).build()) {
            HttpRequest peticion = HttpRequest.newBuilder(URI.create(direccion))
                    .timeout(ESPERA_MAXIMA).build();
            HttpResponse<Void> respuesta =
                    cliente.send(peticion, HttpResponse.BodyHandlers.discarding());
            return respuesta.statusCode() == 200;
        } catch (Exception error) {
            // Docker guarda este texto; se ve con "docker inspect".
            System.err.println("Sin respuesta de salud: " + error);
            return false;
        }
    }
}
