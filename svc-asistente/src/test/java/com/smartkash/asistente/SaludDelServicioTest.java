package com.smartkash.asistente;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

/** Comprueba que sin token solo responden las dos rutas de salud, y solo con el estado. */
@SpringBootTest
class SaludDelServicioTest extends PruebaConContenedores {

    @Autowired
    private WebApplicationContext contexto;

    private MockMvc mvc;

    @BeforeEach
    void preparar() {
        mvc = MockMvcBuilders.webAppContextSetup(contexto).apply(springSecurity()).build();
    }

    /** Las dos rutas de salud responden sin credenciales y sin detalles internos. */
    @ParameterizedTest
    @ValueSource(strings = {"/actuator/health/liveness", "/actuator/health/readiness"})
    void la_salud_responde_sin_token_y_sin_detalles(String ruta) throws Exception {
        MockHttpServletResponse respuesta = mvc.perform(get(ruta)).andReturn().getResponse();

        assertThat(respuesta.getStatus()).isEqualTo(200);
        assertThat(respuesta.getContentAsString()).isEqualTo("{\"status\":\"UP\"}");
    }

    /** El resto de la supervisión exige token. */
    @ParameterizedTest
    @ValueSource(strings = {"/actuator", "/actuator/health", "/actuator/env", "/actuator/beans",
            "/actuator/heapdump"})
    void el_resto_de_la_supervision_sigue_cerrado(String ruta) throws Exception {
        assertThat(mvc.perform(get(ruta)).andReturn().getResponse().getStatus()).isEqualTo(401);
    }
}
