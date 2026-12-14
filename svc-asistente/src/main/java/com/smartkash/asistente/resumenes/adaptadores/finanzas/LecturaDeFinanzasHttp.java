package com.smartkash.asistente.resumenes.adaptadores.finanzas;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.smartkash.asistente.resumenes.dominio.GastoDeCategoria;
import com.smartkash.asistente.resumenes.dominio.MesDeEvolucion;
import com.smartkash.asistente.resumenes.puertos.FinanzasNoDisponible;
import com.smartkash.asistente.resumenes.puertos.LecturaDeFinanzas;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.math.BigDecimal;
import java.net.http.HttpClient;
import java.time.YearMonth;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Lee los agregados del usuario en las rutas de informes del servicio de finanzas, reenviando su
 * token: finanzas decide de quién son los datos.
 *
 * <p>Cualquier fallo (sin conexión, espera agotada, respuesta de error o cuerpo inválido) termina
 * en {@link FinanzasNoDisponible}, sin reintentos. En el log solo queda el tipo de fallo: el
 * mensaje original puede incluir la dirección y parte de la respuesta.</p>
 */
final class LecturaDeFinanzasHttp implements LecturaDeFinanzas {

    private static final Logger LOG = LoggerFactory.getLogger(LecturaDeFinanzasHttp.class);

    private static final String EVOLUCION = "/api/v1/dashboard/evolucion?mes={mes}";
    private static final String DISTRIBUCION = "/api/v1/dashboard/distribucion?mes={mes}";

    private final RestClient cliente;
    private final Supplier<String> tokenDelUsuario;

    /**
     * Crea el adaptador. No conecta con finanzas hasta la primera lectura.
     *
     * @param propiedades     dirección y tiempos máximos
     * @param tokenDelUsuario da el token de la petición en curso
     */
    LecturaDeFinanzasHttp(PropiedadesDeFinanzas propiedades, Supplier<String> tokenDelUsuario) {
        // Sin redirecciones: seguirlas podría llevar el token a otro servidor.
        HttpClient http = HttpClient.newBuilder()
                .connectTimeout(propiedades.tiempoConexion())
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
        JdkClientHttpRequestFactory fabrica = new JdkClientHttpRequestFactory(http);
        fabrica.setReadTimeout(propiedades.tiempoLectura());
        this.cliente = RestClient.builder().baseUrl(propiedades.url()).requestFactory(fabrica).build();
        this.tokenDelUsuario = tokenDelUsuario;
    }

    @Override
    public List<MesDeEvolucion> ultimosMeses(YearMonth hasta, int cantidad) {
        return leer(EVOLUCION, hasta, Evolucion.class, evolucion -> {
            List<MesDeEvolucion> todos = evolucion.meses().stream()
                    .map(mes -> new MesDeEvolucion(mes.mes(), mes.ingresos(), mes.gastos()))
                    .toList();
            List<MesDeEvolucion> ultimos = todos.subList(todos.size() - cantidad, todos.size());
            for (int i = 0; i < cantidad; i++) {
                if (!ultimos.get(i).mes().equals(hasta.minusMonths(cantidad - 1L - i))) {
                    throw new IllegalArgumentException("Los meses recibidos no son los pedidos");
                }
            }
            return ultimos;
        });
    }

    @Override
    public List<GastoDeCategoria> gastoPorCategoria(YearMonth mes) {
        return leer(DISTRIBUCION, mes, Parte[].class, partes -> Arrays.stream(partes)
                .map(parte -> new GastoDeCategoria(parte.categoriaId(), parte.nombre(), parte.total()))
                .toList());
    }

    private <C, R> R leer(String ruta, YearMonth mes, Class<C> tipo, Function<C, R> convertir) {
        String token = tokenDelUsuario.get();
        try {
            C cuerpo = cliente.get().uri(ruta, mes)
                    .headers(cabeceras -> cabeceras.setBearerAuth(token))
                    .retrieve()
                    .body(tipo);
            return convertir.apply(cuerpo);
        } catch (RuntimeException error) {
            // Incluye los cuerpos vacíos o incompletos, que fallan al convertirlos al dominio.
            LOG.warn("No se pudo leer de finanzas: {}", tipoDeFallo(error));
            throw new FinanzasNoDisponible();
        }
    }

    private static String tipoDeFallo(RuntimeException error) {
        return error instanceof RestClientResponseException respuesta
                ? "respuesta " + respuesta.getStatusCode().value()
                : error.getClass().getSimpleName();
    }

    /** Parte que se usa de la evolución; los demás campos se ignoran. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    private record Evolucion(List<Mes> meses) {

        @JsonIgnoreProperties(ignoreUnknown = true)
        private record Mes(YearMonth mes, BigDecimal ingresos, BigDecimal gastos) {
        }
    }

    /** Parte que se usa de cada categoría de la distribución; los demás campos se ignoran. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    private record Parte(UUID categoriaId, String nombre, BigDecimal total) {
    }
}
