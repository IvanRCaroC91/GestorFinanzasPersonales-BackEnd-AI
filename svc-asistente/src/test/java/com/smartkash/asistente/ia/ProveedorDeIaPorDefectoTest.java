package com.smartkash.asistente.ia;

import com.smartkash.asistente.resumenes.adaptadores.ia.RedactorSimulado;
import com.smartkash.asistente.resumenes.puertos.RedactorDeResumen;
import com.smartkash.asistente.PruebaConContenedores;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Sin configurar nada, la IA sigue siendo la simulada: no se crea ningún cliente de Ollama y
 * ningún dato sale del servicio.
 */
@SpringBootTest
class ProveedorDeIaPorDefectoTest extends PruebaConContenedores {

    @Autowired
    private ApplicationContext contexto;

    @Test
    void por_defecto_se_usa_el_redactor_simulado_y_no_existe_cliente_de_ollama() {
        assertThat(contexto.getBean(RedactorDeResumen.class)).isInstanceOf(RedactorSimulado.class);
        assertThat(contexto.getBeansOfType(ChatModel.class)).isEmpty();
    }
}
