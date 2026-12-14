package com.smartkash.finanzas.ia;

import com.smartkash.finanzas.PruebaConContenedores;
import com.smartkash.finanzas.sugerencias.adaptadores.ia.ProveedorSimulado;
import com.smartkash.finanzas.sugerencias.puertos.ProveedorDeSugerencias;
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
    void por_defecto_se_usa_el_proveedor_simulado_y_no_existe_cliente_de_ollama() {
        assertThat(contexto.getBean(ProveedorDeSugerencias.class)).isInstanceOf(ProveedorSimulado.class);
        assertThat(contexto.getBeansOfType(ChatModel.class)).isEmpty();
    }
}
