package com.smartkash.finanzas.ia;

import com.smartkash.finanzas.OllamaFalso;
import com.smartkash.finanzas.PruebaConContenedores;
import com.smartkash.finanzas.asistente.adaptadores.ia.RedactorOllama;
import com.smartkash.finanzas.asistente.puertos.RedactorDeResumen;
import com.smartkash.finanzas.sugerencias.adaptadores.ia.ProveedorOllama;
import com.smartkash.finanzas.sugerencias.puertos.ProveedorDeSugerencias;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * Con el proveedor Ollama elegido y Ollama apagado, el servicio arranca igual y los dos
 * endpoints de IA responden sin error 500: la sugerencia sale vacía y el resumen usa la
 * plantilla.
 */
@SpringBootTest(properties = {
        "smartkash.ia.proveedor=ollama",
        "smartkash.ia.consentimiento=concedido",
        "smartkash.ia.tiempo-maximo=5s"})
class OllamaApagadoTest extends PruebaConContenedores {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    @DynamicPropertySource
    static void ollamaApagado(DynamicPropertyRegistry registro) {
        registro.add("smartkash.ia.ollama.url", OllamaFalso::direccionApagada);
    }

    @Autowired
    private WebApplicationContext contexto;

    private MockMvc mvc;
    private final UUID ana = UUID.randomUUID();

    @BeforeEach
    void preparar() {
        mvc = MockMvcBuilders.webAppContextSetup(contexto).apply(springSecurity()).build();
    }

    @Test
    void arranca_con_los_adaptadores_de_ollama() {
        assertThat(contexto.getBean(ProveedorDeSugerencias.class)).isInstanceOf(ProveedorOllama.class);
        assertThat(contexto.getBean(RedactorDeResumen.class)).isInstanceOf(RedactorOllama.class);
    }

    @Test
    void la_sugerencia_responde_200_sin_categoria() throws Exception {
        mvc.perform(get("/api/v1/categorias").with(tokenDe(ana))).andReturn();

        MvcResult resultado = mvc.perform(get("/api/v1/movimientos/sugerencia").with(tokenDe(ana))
                .param("descripcion", "Uber al aeropuerto").param("importe", "18500.00").param("tipo", "GASTO"))
                .andReturn();

        assertThat(resultado.getResponse().getStatus()).isEqualTo(200);
        assertThat(cuerpo(resultado).get("origen").asString()).isEqualTo("NINGUNA");
    }

    @Test
    void el_resumen_responde_201_con_la_plantilla() throws Exception {
        MvcResult resultado = mvc.perform(post("/api/v1/asistente/resumenes").with(tokenDe(ana))
                .contentType(MediaType.APPLICATION_JSON).content("{\"mes\":\"2026-11\"}")).andReturn();

        assertThat(resultado.getResponse().getStatus()).isEqualTo(201);
        assertThat(cuerpo(resultado).get("origen").asString()).isEqualTo("PLANTILLA");
    }

    private static RequestPostProcessor tokenDe(UUID usuario) {
        return jwt().jwt(token -> token.subject(usuario.toString()));
    }

    private static JsonNode cuerpo(MvcResult resultado) throws Exception {
        return JSON.readTree(resultado.getResponse().getContentAsString(StandardCharsets.UTF_8));
    }
}
