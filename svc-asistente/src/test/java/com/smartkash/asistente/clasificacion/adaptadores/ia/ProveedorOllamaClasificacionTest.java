package com.smartkash.asistente.clasificacion.adaptadores.ia;

import com.smartkash.asistente.OllamaFalso;
import com.smartkash.asistente.clasificacion.dominio.CategoriaCandidata;
import com.smartkash.asistente.clasificacion.dominio.ConsultaDeClasificacion;
import com.smartkash.asistente.clasificacion.dominio.RespuestaDelProveedor;
import com.smartkash.asistente.clasificacion.dominio.SolicitudAlProveedor;
import com.smartkash.asistente.clasificacion.dominio.TipoDeMovimiento;
import com.smartkash.asistente.ia.ClienteDeOllama;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ProveedorOllamaClasificacionTest {

    private final UUID mercado = UUID.randomUUID();
    private final UUID transporte = UUID.randomUUID();
    private final SolicitudAlProveedor solicitud = SolicitudAlProveedor.minimizar(
            new ConsultaDeClasificacion("Uber al aeropuerto", null, new BigDecimal("19000"),
                    TipoDeMovimiento.GASTO,
                    List.of(new CategoriaCandidata(mercado, "Mercado"),
                            new CategoriaCandidata(transporte, "Transporte"))));
    private final OllamaFalso ollama = OllamaFalso.arrancar();
    private final ProveedorOllama proveedor = new ProveedorOllama(
            ClienteDeOllama.crear(ollama.direccion(), "qwen2.5:3b", Duration.ofSeconds(5)));

    @AfterEach
    void detenerServidor() {
        ollama.close();
    }

    @Test
    void convierte_la_respuesta_del_modelo_a_una_categoria_candidata() {
        ollama.responder("{\"categoria\": 2, \"confianza\": 0.82}");

        Optional<RespuestaDelProveedor> respuesta = proveedor.clasificar(solicitud);

        assertThat(respuesta).contains(new RespuestaDelProveedor(transporte, new BigDecimal("0.82")));
        String enviado = ollama.recibidos().getFirst();
        assertThat(enviado).contains("qwen2.5:3b", "Uber al aeropuerto", "Transporte");
        assertThat(enviado).doesNotContain(mercado.toString(), transporte.toString());
    }

    @Test
    void descarta_respuestas_mal_formadas_o_fuera_de_la_lista() {
        for (String contenido : List.of(
                "Creo que es Transporte",
                "{\"categoria\": 7, \"confianza\": 0.9}",
                "{\"categoria\": \"Transporte\", \"confianza\": 0.9}",
                "{\"categoria\": 1}",
                "")) {
            ollama.responder(contenido);
            assertThat(proveedor.clasificar(solicitud)).isEmpty();
        }
    }

    @Test
    void si_el_proveedor_esta_apagado_la_llamada_falla_sin_esperar_mas_que_el_timeout() {
        ProveedorOllama apagado = new ProveedorOllama(
                ClienteDeOllama.crear(OllamaFalso.direccionApagada(), "qwen2.5:3b", Duration.ofSeconds(5)));

        long inicio = System.nanoTime();
        assertThatThrownBy(() -> apagado.clasificar(solicitud)).isInstanceOf(RuntimeException.class);
        assertThat(Duration.ofNanos(System.nanoTime() - inicio)).isLessThan(Duration.ofSeconds(5));
    }
}
