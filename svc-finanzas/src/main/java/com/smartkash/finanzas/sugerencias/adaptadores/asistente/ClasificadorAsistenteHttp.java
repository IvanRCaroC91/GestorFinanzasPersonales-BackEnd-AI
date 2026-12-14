package com.smartkash.finanzas.sugerencias.adaptadores.asistente;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.smartkash.finanzas.sugerencias.dominio.CategoriaCandidata;
import com.smartkash.finanzas.sugerencias.dominio.ConsultaDeSugerencia;
import com.smartkash.finanzas.sugerencias.dominio.RespuestaDelProveedor;
import com.smartkash.finanzas.sugerencias.dominio.TipoDeMovimiento;
import com.smartkash.finanzas.sugerencias.puertos.ClasificadorDeIa;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.math.BigDecimal;
import java.net.http.HttpClient;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Adaptador HTTP que delega la clasificación con IA al servicio de asistente
 * ({@code POST /interno/clasificar}), reenviando el token del usuario y sin seguir redirecciones.
 *
 * <p>Cualquier fallo de red, respuesta de error o cuerpo inválido se registra solo con el tipo de
 * fallo (sin token, URL ni cifras) y lanza {@link IllegalStateException} para que el caso de uso
 * responda sin sugerencia ({@code NINGUNA}).</p>
 */
final class ClasificadorAsistenteHttp implements ClasificadorDeIa {

    private static final Logger LOG = LoggerFactory.getLogger(ClasificadorAsistenteHttp.class);
    private static final String RUTA = "/interno/clasificar";

    private final RestClient cliente;

    ClasificadorAsistenteHttp(PropiedadesDelAsistente propiedades) {
        // Sin redirecciones: seguirlas podría llevar el token a otro servidor.
        HttpClient http = HttpClient.newBuilder()
                .connectTimeout(propiedades.tiempoConexion())
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
        JdkClientHttpRequestFactory fabrica = new JdkClientHttpRequestFactory(http);
        fabrica.setReadTimeout(propiedades.tiempoLectura());
        this.cliente = RestClient.builder().baseUrl(propiedades.url()).requestFactory(fabrica).build();
    }

    @Override
    public Optional<RespuestaDelProveedor> clasificar(ConsultaDeSugerencia consulta,
                                                    List<CategoriaCandidata> candidatas, String token) {
        if (token == null || token.isBlank()) {
            throw new IllegalStateException("Falta el token del usuario");
        }
        SolicitudInterna cuerpo = new SolicitudInterna(
                consulta.descripcion(),
                consulta.comercio(),
                consulta.importe(),
                consulta.tipo(),
                candidatas.stream().map(c -> new CategoriaInterna(c.id(), c.nombre())).toList());
        try {
            RespuestaInterna respuesta = cliente.post().uri(RUTA)
                    .headers(cabeceras -> cabeceras.setBearerAuth(token))
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(cuerpo)
                    .retrieve()
                    .body(RespuestaInterna.class);
            if (respuesta == null || respuesta.origen() == null) {
                throw new IllegalStateException("Respuesta vacía del asistente");
            }
            if ("NINGUNA".equals(respuesta.origen())) {
                return Optional.empty();
            }
            if (!"IA".equals(respuesta.origen()) || respuesta.categoriaId() == null || respuesta.confianza() == null) {
                throw new IllegalStateException("Respuesta inválida del asistente");
            }
            return Optional.of(new RespuestaDelProveedor(respuesta.categoriaId(), respuesta.confianza()));
        } catch (RuntimeException error) {
            LOG.warn("No se pudo clasificar con el asistente: {}", tipoDeFallo(error));
            throw new IllegalStateException("Asistente no disponible");
        }
    }

    private static String tipoDeFallo(RuntimeException error) {
        return error instanceof RestClientResponseException respuesta
                ? "respuesta " + respuesta.getStatusCode().value()
                : error.getClass().getSimpleName();
    }

    private record SolicitudInterna(String descripcion, String comercio, BigDecimal importe,
                                    TipoDeMovimiento tipo, List<CategoriaInterna> categorias) {
    }

    private record CategoriaInterna(UUID id, String nombre) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record RespuestaInterna(UUID categoriaId, String origen, BigDecimal confianza) {
    }
}
