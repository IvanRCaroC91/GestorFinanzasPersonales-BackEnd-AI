package com.smartkash.asistente.resumenes.adaptadores.web;

import com.smartkash.asistente.resumenes.puertos.LecturaDeFinanzas;
import com.smartkash.asistente.resumenes.puertos.RedactorDeResumen;
import com.smartkash.asistente.PruebaConContenedores;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * Con la configuración por defecto el consentimiento de IA está denegado: el resumen responde
 * 403 con su código y no se llama ni al redactor ni a finanzas.
 */
@SpringBootTest
class ResumenesSinConsentimientoTest extends PruebaConContenedores {

    @Autowired
    private WebApplicationContext contexto;

    @MockitoSpyBean
    private RedactorDeResumen redactor;

    @MockitoSpyBean
    private LecturaDeFinanzas finanzas;

    @Test
    void sin_consentimiento_responde_403_sin_llamar_al_redactor_ni_a_finanzas() throws Exception {
        MockMvc mvc = MockMvcBuilders.webAppContextSetup(contexto).apply(springSecurity()).build();

        MvcResult resultado = mvc.perform(post("/api/v1/asistente/resumenes")
                .with(jwt().jwt(token -> token.subject(UUID.randomUUID().toString())))
                .contentType(MediaType.APPLICATION_JSON).content("{\"mes\":\"2026-11\"}")).andReturn();

        assertThat(resultado.getResponse().getStatus()).isEqualTo(403);
        assertThat(resultado.getResponse().getContentType()).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        JsonNode problema = JsonMapper.builder().build()
                .readTree(resultado.getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertThat(problema.get("type").asString()).isEqualTo("/problemas/prohibido");
        assertThat(problema.get("codigo").asString()).isEqualTo("CONSENTIMIENTO_IA_REQUERIDO");
        verify(redactor, never()).redactar(any());
        verifyNoInteractions(finanzas);
    }
}
