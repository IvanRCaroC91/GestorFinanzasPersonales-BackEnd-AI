package com.smartkash.finanzas.sugerencias.adaptadores.ia;

import com.smartkash.finanzas.sugerencias.dominio.CategoriaCandidata;
import com.smartkash.finanzas.sugerencias.dominio.RespuestaDelProveedor;
import com.smartkash.finanzas.sugerencias.dominio.SolicitudAlProveedor;
import com.smartkash.finanzas.sugerencias.dominio.TipoDeMovimiento;
import com.smartkash.finanzas.sugerencias.puertos.ProveedorDeSugerencias;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.ollama.api.OllamaChatOptions;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Optional;

/**
 * Proveedor de sugerencias con un modelo de Ollama. Recibe la solicitud ya depurada (descripción,
 * comercio y nombres de categoría sin correos, teléfonos ni números largos) y pide al modelo que
 * elija una candidata por su número en la lista, en JSON.
 *
 * <p>Las candidatas viajan numeradas, sin sus identificadores. Si la respuesta no es el JSON
 * pedido o el número no está en la lista, no hay sugerencia. Si Ollama falla o no responde, lanza
 * la excepción y el caso de uso la convierte en «sin sugerencia».</p>
 */
public final class ProveedorOllama implements ProveedorDeSugerencias {

    static final String INSTRUCCIONES = """
            Clasificas movimientos de finanzas personales de una persona en Colombia.
            Responde solo en español de Colombia. Los importes están en pesos colombianos.
            Elige una sola categoría de la lista que recibes, por su número. No inventes categorías.
            No calcules ni sumes cifras nuevas; usa únicamente los números que recibes.
            Responde solo con JSON, sin texto adicional: {"categoria": <número>, "confianza": <entre 0 y 1>}.
            Si ninguna categoría encaja, responde {"categoria": 0, "confianza": 0}.""";

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final ChatModel modelo;

    /** @param modelo cliente de chat de Ollama */
    public ProveedorOllama(ChatModel modelo) {
        this.modelo = modelo;
    }

    /**
     * Pide al modelo que elija una de las candidatas.
     *
     * @param solicitud carga mínima, ya depurada
     * @return la candidata elegida y la confianza declarada, o vacío si la respuesta no sirve
     */
    @Override
    public Optional<RespuestaDelProveedor> sugerir(SolicitudAlProveedor solicitud) {
        Prompt prompt = new Prompt(
                List.of(new SystemMessage(INSTRUCCIONES), new UserMessage(mensaje(solicitud))), opcionesJson());
        ChatResponse respuesta = modelo.call(prompt);
        String texto = respuesta == null || respuesta.getResult() == null
                ? null : respuesta.getResult().getOutput().getText();
        return interpretar(texto, solicitud.candidatas());
    }

    /**
     * Las opciones del cliente (modelo y temperatura) más el formato JSON. Se parte de las del
     * cliente porque unas opciones nuevas en la llamada reemplazarían el modelo y la temperatura.
     */
    private OllamaChatOptions opcionesJson() {
        OllamaChatOptions.Builder base = modelo.getOptions() instanceof OllamaChatOptions delCliente
                ? delCliente.mutate() : OllamaChatOptions.builder();
        return base.format("json").build();
    }

    private static String mensaje(SolicitudAlProveedor solicitud) {
        StringBuilder texto = new StringBuilder()
                .append("Tipo de movimiento: ")
                .append(solicitud.tipo() == TipoDeMovimiento.GASTO ? "gasto" : "ingreso").append('\n')
                .append("Descripción: ").append(solicitud.descripcion()).append('\n');
        if (solicitud.comercio() != null) {
            texto.append("Comercio: ").append(solicitud.comercio()).append('\n');
        }
        texto.append("Importe aproximado: ").append(solicitud.importeAproximado().toPlainString())
                .append(" pesos\n").append("Categorías:\n");
        List<CategoriaCandidata> candidatas = solicitud.candidatas();
        for (int i = 0; i < candidatas.size(); i++) {
            texto.append(i + 1).append(". ").append(candidatas.get(i).nombre()).append('\n');
        }
        return texto.toString();
    }

    /** Convierte el JSON del modelo en respuesta; cualquier cosa distinta de lo pedido es vacío. */
    private static Optional<RespuestaDelProveedor> interpretar(String texto, List<CategoriaCandidata> candidatas) {
        if (texto == null || texto.isBlank()) {
            return Optional.empty();
        }
        try {
            JsonNode json = JSON.readTree(texto);
            JsonNode categoria = json.get("categoria");
            JsonNode confianza = json.get("confianza");
            if (categoria == null || !categoria.isIntegralNumber() || confianza == null || !confianza.isNumber()) {
                return Optional.empty();
            }
            int posicion = categoria.asInt();
            if (posicion < 1 || posicion > candidatas.size()) {
                return Optional.empty();
            }
            BigDecimal valor = confianza.decimalValue().setScale(2, RoundingMode.HALF_UP);
            return Optional.of(new RespuestaDelProveedor(candidatas.get(posicion - 1).id(), valor));
        } catch (JacksonException error) {
            return Optional.empty();
        }
    }
}
