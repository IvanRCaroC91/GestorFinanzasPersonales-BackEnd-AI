package com.smartkash.finanzas.sugerencias.adaptadores.ia;

import com.smartkash.finanzas.OllamaFalso;
import com.smartkash.finanzas.ia.ClienteDeOllama;
import com.smartkash.finanzas.sugerencias.dominio.CategoriaCandidata;
import com.smartkash.finanzas.sugerencias.dominio.RespuestaDelProveedor;
import com.smartkash.finanzas.sugerencias.dominio.SolicitudAlProveedor;
import com.smartkash.finanzas.sugerencias.dominio.TipoDeMovimiento;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Pruebas del proveedor de sugerencias con Ollama, contra un servidor HTTP falso: no hace falta
 * un modelo real.
 */
class ProveedorOllamaTest {

    private static final Duration TIEMPO_MAXIMO = Duration.ofSeconds(5);
    private static final UUID MERCADO = UUID.randomUUID();
    private static final UUID TRANSPORTE = UUID.randomUUID();
    private static final SolicitudAlProveedor SOLICITUD = new SolicitudAlProveedor("Uber al aeropuerto", null,
            TipoDeMovimiento.GASTO, new BigDecimal("19000"),
            List.of(new CategoriaCandidata(MERCADO, "Mercado"), new CategoriaCandidata(TRANSPORTE, "Transporte")));

    private final OllamaFalso ollama = OllamaFalso.arrancar();
    private final ProveedorOllama proveedor = new ProveedorOllama(
            ClienteDeOllama.crear(ollama.direccion(), "qwen2.5:3b", TIEMPO_MAXIMO));

    @AfterEach
    void parar() {
        ollama.close();
    }

    @Test
    void una_respuesta_valida_se_convierte_en_la_categoria_elegida() {
        ollama.responder("{\"categoria\": 2, \"confianza\": 0.82}");

        Optional<RespuestaDelProveedor> respuesta = proveedor.sugerir(SOLICITUD);

        assertThat(respuesta).contains(new RespuestaDelProveedor(TRANSPORTE, new BigDecimal("0.82")));
        String enviado = ollama.recibidos().getFirst();
        assertThat(enviado).contains("qwen2.5:3b", "Uber al aeropuerto", "Transporte", "\"temperature\"");
        assertThat(enviado).doesNotContain(MERCADO.toString(), TRANSPORTE.toString());
    }

    @ParameterizedTest
    @ValueSource(strings = {"Creo que es Transporte", "{\"categoria\": 7, \"confianza\": 0.9}",
            "{\"categoria\": \"Transporte\"}", "{\"confianza\": 0.9}", ""})
    void una_respuesta_inservible_o_fuera_de_las_candidatas_no_da_sugerencia(String contenido) {
        ollama.responder(contenido);

        assertThat(proveedor.sugerir(SOLICITUD)).isEmpty();
    }

    @Test
    void con_ollama_apagado_falla_rapido_y_el_caso_de_uso_lo_convierte_en_sin_sugerencia() {
        ProveedorOllama apagado = new ProveedorOllama(
                ClienteDeOllama.crear(OllamaFalso.direccionApagada(), "qwen2.5:3b", TIEMPO_MAXIMO));

        long inicio = System.nanoTime();
        assertThatThrownBy(() -> apagado.sugerir(SOLICITUD)).isInstanceOf(RuntimeException.class);
        assertThat(Duration.ofNanos(System.nanoTime() - inicio)).isLessThan(TIEMPO_MAXIMO);
    }
}
