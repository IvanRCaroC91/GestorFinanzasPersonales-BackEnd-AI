package com.smartkash.identidad;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

/**
 * Comprueba las rutas con las que Docker pregunta si el servicio de identidad está sano.
 *
 * <p>Qué se prueba: que las dos rutas de salud responden sin credenciales y solo con el estado,
 * sin contar nada del interior (bases de datos, versiones, discos), y que el resto de rutas de
 * supervisión sigue cerrado. Una ruta como la de configuración revelaría datos útiles para un
 * atacante.</p>
 *
 * <p>Necesita Docker abierto.</p>
 */
@SpringBootTest
class SaludDelServicioTest extends PruebaConContenedores {

    @Autowired
    private WebApplicationContext contexto;

    @Autowired
    private Environment entorno;

    private MockMvc mvc;

    @BeforeEach
    void preparar() {
        mvc = MockMvcBuilders.webAppContextSetup(contexto).apply(springSecurity()).build();
    }

    /** "Estoy vivo" y "puedo atender" responden sin credenciales y solo dicen el estado. */
    @ParameterizedTest
    @ValueSource(strings = {"/actuator/health/liveness", "/actuator/health/readiness"})
    void la_salud_responde_sin_credenciales_y_sin_detalles(String ruta) throws Exception {
        MockHttpServletResponse respuesta = mvc.perform(get(ruta)).andReturn().getResponse();

        assertThat(respuesta.getStatus()).isEqualTo(200);
        assertThat(respuesta.getContentAsString()).isEqualTo("{\"status\":\"UP\"}");
    }

    /** Sin credenciales no se llega a ninguna otra ruta de supervisión. */
    @ParameterizedTest
    @ValueSource(strings = {"/actuator", "/actuator/health", "/actuator/env", "/actuator/beans",
            "/actuator/heapdump", "/actuator/health/readiness/db"})
    void el_resto_de_la_supervision_sigue_cerrado(String ruta) throws Exception {
        MockHttpServletResponse respuesta = mvc.perform(get(ruta)).andReturn().getResponse();

        assertThat(respuesta.getStatus()).isEqualTo(401);
    }

    /**
     * "Puedo atender" depende de la base de datos y de nada más: sin ella el servicio no sirve,
     * pero si fallan el correo o Eureka sigue atendiendo y no debe darse por enfermo.
     */
    @Test
    void poder_atender_depende_solo_de_la_base_de_datos() {
        assertThat(entorno.getProperty("management.endpoint.health.group.readiness.include"))
                .isEqualTo("readinessState,db");
    }
}
