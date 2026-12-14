package com.smartkash.asistente.resumenes.adaptadores.ia;

import com.smartkash.asistente.resumenes.dominio.DepuradorDeTexto;
import com.smartkash.asistente.resumenes.dominio.HechosDelMes;
import com.smartkash.asistente.resumenes.dominio.PlantillaDeResumen;
import com.smartkash.asistente.resumenes.puertos.RedactorDeResumen;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;

import java.util.List;

/**
 * Redactor del resumen del mes con un modelo de Ollama. Envía los hechos ya calculados, con las
 * cifras en el formato común y los nombres de categoría depurados, y devuelve el texto tal cual.
 *
 * <p>No comprueba el texto: lo hace el caso de uso, que usa la plantilla si el modelo escribe un
 * número que no está en los hechos. Si Ollama falla o no responde, lanza la excepción y el caso
 * de uso usa la plantilla.</p>
 */
public final class RedactorOllama implements RedactorDeResumen {

    static final String INSTRUCCIONES = """
            Redactas el resumen mensual de las finanzas personales de una persona en Colombia.
            Responde solo en español de Colombia, tuteando, en un párrafo de tres a cinco frases, sin títulos ni listas.
            Los importes están en pesos colombianos; escríbelos exactamente como los recibes, por ejemplo $134.000.
            Solo puedes escribir las cifras que aparecen literalmente en los hechos, copiadas tal cual.
            Está prohibido escribir porcentajes, proporciones, totales, diferencias o cualquier otra cifra que no venga literalmente en los hechos, aunque puedas calcularla.
            Si un porcentaje aparece en los hechos, cópialo igual; si no aparece, no escribas ninguno.
            No escribas fechas en números. No des consejos financieros.""";

    private final ChatModel modelo;

    /** @param modelo cliente de chat de Ollama */
    public RedactorOllama(ChatModel modelo) {
        this.modelo = modelo;
    }

    /**
     * Pide al modelo el texto del resumen.
     *
     * @param hechos cifras agregadas del mes
     * @return el texto del modelo, o vacío si no escribió nada
     */
    @Override
    public String redactar(HechosDelMes hechos) {
        String datos = "Hechos del mes:\n" + PlantillaDeResumen.redactar(conNombresDepurados(hechos));
        ChatResponse respuesta = modelo.call(new Prompt(List.of(new SystemMessage(INSTRUCCIONES),
                new UserMessage(datos))));
        if (respuesta == null || respuesta.getResult() == null) {
            return "";
        }
        String texto = respuesta.getResult().getOutput().getText();
        return texto == null ? "" : texto.strip();
    }

    /** Copia de los hechos con los nombres de categoría sin correos, teléfonos ni números largos. */
    private static HechosDelMes conNombresDepurados(HechosDelMes hechos) {
        HechosDelMes.CategoriaDestacada mayor = hechos.categoriaConMasGasto();
        HechosDelMes.SubidaDeCategoria subida = hechos.categoriaQueMasSubio();
        return new HechosDelMes(hechos.mes(), hechos.ingresos(), hechos.gastos(), hechos.balance(),
                hechos.variacionGasto(),
                mayor == null ? null
                        : new HechosDelMes.CategoriaDestacada(DepuradorDeTexto.depurar(mayor.nombre()), mayor.total()),
                subida == null ? null
                        : new HechosDelMes.SubidaDeCategoria(DepuradorDeTexto.depurar(subida.nombre()), subida.total(),
                                subida.promedioTresMeses(), subida.variacion()));
    }
}
