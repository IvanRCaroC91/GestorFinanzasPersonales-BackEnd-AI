package com.smartkash.finanzas.sugerencias.adaptadores.web;

import com.smartkash.finanzas.PruebaConContenedores;
import com.smartkash.finanzas.sugerencias.puertos.ProveedorDeSugerencias;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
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
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * Pruebas HTTP con la configuración por defecto, que no concede el consentimiento de IA: nada
 * llega al proveedor ni consume cuota, la respuesta es 200 sin sugerencia y no 403, y la regla
 * del comercio sigue funcionando porque no usa IA.
 */
@SpringBootTest
class SugerenciasSinConsentimientoTest extends PruebaConContenedores {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Autowired
    private WebApplicationContext contexto;

    @Autowired
    private JdbcTemplate jdbc;

    @MockitoSpyBean
    private ProveedorDeSugerencias proveedor;

    private MockMvc mvc;

    private final UUID ana = UUID.randomUUID();

    @BeforeEach
    void preparar() throws Exception {
        mvc = MockMvcBuilders.webAppContextSetup(contexto).apply(springSecurity()).build();
        // Siembra las categorías iniciales, entre ellas Transporte y Mercado.
        mvc.perform(get("/api/v1/categorias").with(tokenDe(ana))).andReturn();
    }

    @Test
    void sin_consentimiento_responde_200_ninguna_sin_llamar_al_proveedor_ni_gastar_cuota() throws Exception {
        MvcResult resultado = mvc.perform(get("/api/v1/movimientos/sugerencia").with(tokenDe(ana))
                .param("descripcion", "Uber al aeropuerto").param("importe", "18500").param("tipo", "GASTO"))
                .andReturn();

        assertThat(resultado.getResponse().getStatus()).isEqualTo(200);
        assertThat(cuerpo(resultado).get("origen").asString()).isEqualTo("NINGUNA");
        verify(proveedor, never()).sugerir(any());
        assertThat(filasDeUsoDeIa()).isZero();
    }

    @Test
    void sin_consentimiento_el_lote_responde_ninguna_en_todos_los_elementos() throws Exception {
        MvcResult resultado = mvc.perform(post("/api/v1/movimientos/sugerencias").with(tokenDe(ana))
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"elementos":[
                          {"clave":"a","descripcion":"Uber","importe":1000,"tipo":"GASTO"},
                          {"clave":"b","descripcion":"Taxi","importe":2000,"tipo":"GASTO"}]}""")).andReturn();

        assertThat(resultado.getResponse().getStatus()).isEqualTo(200);
        JsonNode resultados = cuerpo(resultado).get("resultados");
        assertThat(resultados).hasSize(2);
        resultados.forEach(elemento -> assertThat(elemento.get("origen").asString()).isEqualTo("NINGUNA"));
        verify(proveedor, never()).sugerir(any());
        assertThat(filasDeUsoDeIa()).isZero();
    }

    @Test
    void sin_consentimiento_la_regla_del_comercio_sigue_sugiriendo() throws Exception {
        UUID mercado = jdbc.queryForObject(
                "SELECT id FROM categorias WHERE usuario_ref = ? AND nombre = 'Mercado'", UUID.class, ana);
        jdbc.update("INSERT INTO comercios (id, usuario_ref, nombre, categoria_id) VALUES (?, ?, 'Carulla', ?)",
                UUID.randomUUID(), ana, mercado);

        MvcResult resultado = mvc.perform(get("/api/v1/movimientos/sugerencia").with(tokenDe(ana))
                .param("descripcion", "Frutas").param("comercio", "Carulla")
                .param("importe", "12000").param("tipo", "GASTO")).andReturn();

        JsonNode sugerencia = cuerpo(resultado);
        assertThat(sugerencia.get("origen").asString()).isEqualTo("REGLA_USUARIO");
        assertThat(sugerencia.get("categoriaId").asString()).isEqualTo(mercado.toString());
        verify(proveedor, never()).sugerir(any());
    }

    private int filasDeUsoDeIa() {
        Integer filas = jdbc.queryForObject("SELECT count(*) FROM uso_ia WHERE usuario_ref = ?", Integer.class, ana);
        return filas == null ? 0 : filas;
    }

    private static RequestPostProcessor tokenDe(UUID usuario) {
        return jwt().jwt(token -> token.subject(usuario.toString()));
    }

    private static JsonNode cuerpo(MvcResult resultado) throws Exception {
        return JSON.readTree(resultado.getResponse().getContentAsString(StandardCharsets.UTF_8));
    }
}
