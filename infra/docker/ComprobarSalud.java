import java.net.HttpURLConnection;
import java.net.URI;

/**
 * Comprobador de salud que Docker ejecuta dentro del contenedor de un servicio.
 *
 * <p>Por qué existe: las imágenes Distroless no traen {@code curl}, {@code wget} ni siquiera
 * una consola, para que un atacante que entrara no encontrara herramientas. Docker necesita
 * algún programa para preguntar al servicio si está vivo, y el único disponible es Java. Este
 * programa hace esa pregunta.</p>
 *
 * <p>Qué hace: pide la dirección que recibe como argumento (la ruta de salud de Actuator,
 * por ejemplo {@code http://localhost:8081/actuator/health}) y termina con código 0 si la
 * respuesta es 200, o con código 1 en cualquier otro caso: otra respuesta, sin respuesta o
 * sin respuesta a tiempo. Docker solo mira ese código: 0 es sano y 1 es enfermo.</p>
 *
 * <p>De dónde viene y a dónde va: se compila durante la construcción de la imagen y se copia
 * a {@code /salud}; la instrucción {@code HEALTHCHECK} del Dockerfile lo ejecuta cada pocos
 * segundos. Solo usa la biblioteca básica de Java, que está en cualquier imagen de Java.</p>
 */
public final class ComprobarSalud {

    /** Tiempo máximo, en milisegundos, para conectar y para recibir la respuesta. */
    private static final int ESPERA_MAXIMA_MS = 3000;

    private ComprobarSalud() {
    }

    /**
     * Consulta la ruta de salud y termina con el código que espera Docker.
     *
     * @param argumentos un único valor: la dirección completa de la ruta de salud
     */
    public static void main(String[] argumentos) {
        if (argumentos.length != 1) {
            System.err.println("Uso: java ComprobarSalud <direccion-de-la-ruta-de-salud>");
            System.exit(1);
        }
        try {
            HttpURLConnection conexion =
                    (HttpURLConnection) URI.create(argumentos[0]).toURL().openConnection();
            conexion.setConnectTimeout(ESPERA_MAXIMA_MS);
            conexion.setReadTimeout(ESPERA_MAXIMA_MS);
            int estado = conexion.getResponseCode();
            conexion.disconnect();
            System.exit(estado == 200 ? 0 : 1);
        } catch (Exception error) {
            // Sin conexión o sin respuesta a tiempo: el servicio no está sano.
            System.exit(1);
        }
    }
}
