package com.smartkash.asistente.resumenes.adaptadores.web;

import com.smartkash.asistente.FinanzasFalso;
import com.smartkash.asistente.PruebaConContenedores;
import com.smartkash.asistente.resumenes.dominio.HechosDelMes;
import com.smartkash.asistente.resumenes.puertos.RedactorDeResumen;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.cfg.JsonNodeFeature;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * Pruebas HTTP del resumen del mes contra un servicio de finanzas falso, que entrega a cada token
 * los datos de su dueño, con el consentimiento de IA concedido y el redactor simulado espiado para
 * ver lo que recibe.
 */
@SpringBootTest(properties = {
        "smartkash.ia.consentimiento=concedido",
        "smartkash.ia.tiempo-maximo=500ms"})
@ExtendWith(OutputCaptureExtension.class)
class ResumenesControllerTest extends PruebaConContenedores {

    private static final FinanzasFalso FINANZAS = FinanzasFalso.arrancar();
    private static final YearMonth NOVIEMBRE = YearMonth.of(2026, 11);

    private static final String RUTA = "/api/v1/asistente/resumenes";
    private static final JsonMapper JSON = JsonMapper.builder()
            .enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS)
            .disable(JsonNodeFeature.STRIP_TRAILING_BIGDECIMAL_ZEROES)
            .build();

    @Autowired
    private WebApplicationContext contexto;

    @MockitoSpyBean
    private RedactorDeResumen redactor;

    private MockMvc mvc;

    private final UUID ana = UUID.randomUUID();
    private final UUID luis = UUID.randomUUID();

    @DynamicPropertySource
    static void direccionDeFinanzas(DynamicPropertyRegistry registro) {
        registro.add("asistente.finanzas.url", FINANZAS::direccion);
    }

    @AfterAll
    static void apagarFinanzas() {
        FINANZAS.close();
    }

    @BeforeEach
    void preparar() {
        FINANZAS.reiniciar();
        mvc = MockMvcBuilders.webAppContextSetup(contexto).apply(springSecurity()).build();
    }

    @Test
    void responde_201_con_el_resumen_y_sus_hechos() throws Exception {
        FINANZAS.gasto(textoDelToken(ana), NOVIEMBRE, UUID.randomUUID(), "Restaurantes", "134000.00");

        MvcResult resultado = pedir(ana, "{\"mes\":\"2026-11\"}");

        assertThat(resultado.getResponse().getStatus()).isEqualTo(201);
        JsonNode resumen = cuerpo(resultado);
        assertThat(campos(resumen)).containsExactlyInAnyOrder(
                "id", "mes", "texto", "origen", "hechos", "descargo", "creadoEn");
        assertThat(resumen.get("mes").asString()).isEqualTo("2026-11");
        assertThat(resumen.get("origen").asString()).isEqualTo("IA");
        assertThat(resumen.get("texto").asString()).contains("$134.000", "Restaurantes");
        assertThat(resumen.get("descargo").asString()).containsIgnoringCase("no es asesoría financiera");
        assertThat(resumen.get("hechos").get("gastos").decimalValue()).isEqualByComparingTo("134000");
        UUID.fromString(resumen.get("id").asString());
    }

    @Test
    void al_redactor_solo_llegan_cifras_agregadas_sin_datos_personales() throws Exception {
        FINANZAS.gasto(textoDelToken(ana), NOVIEMBRE, UUID.randomUUID(), "Mercado", "50000.00");
        ArgumentCaptor<HechosDelMes> enviados = ArgumentCaptor.forClass(HechosDelMes.class);

        mvc.perform(post(RUTA).with(jwt().jwt(token -> token.tokenValue(textoDelToken(ana)).subject(ana.toString())
                        .claim("email", "ana.perez@correo.com").claim("name", "Ana Pérez")))
                .contentType(MediaType.APPLICATION_JSON).content("{\"mes\":\"2026-11\"}")).andReturn();

        verify(redactor).redactar(enviados.capture());
        String carga = enviados.getValue().toString();
        assertThat(carga).doesNotContain(ana.toString(), "ana.perez", "@", "Ana Pérez", "Compra en el centro");
        assertThat(carga).contains("Mercado");
    }

    @Test
    void un_usuario_no_ve_las_cifras_de_otro() throws Exception {
        FINANZAS.gasto(textoDelToken(luis), NOVIEMBRE, UUID.randomUUID(), "Viajes", "987654.00");

        JsonNode deAna = cuerpo(pedir(ana, "{\"mes\":\"2026-11\"}"));
        JsonNode deLuis = cuerpo(pedir(luis, "{\"mes\":\"2026-11\"}"));

        assertThat(deAna.get("hechos").get("gastos").decimalValue()).isEqualByComparingTo("0");
        assertThat(deAna.get("hechos").get("categoriaConMasGasto").isNull()).isTrue();
        assertThat(deAna.get("texto").asString()).doesNotContain("987.654", "Viajes");
        assertThat(deLuis.get("hechos").get("gastos").decimalValue()).isEqualByComparingTo("987654");
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"mes\":null}", "{\"mes\":\"2026-13\"}", "{\"mes\":\"noviembre\"}",
            "{\"mes\":\"2026-11\",\"usuarioId\":\"x\"}"})
    void un_mes_ausente_o_mal_formado_responde_400(String json) throws Exception {
        MvcResult resultado = pedir(ana, json);

        assertThat(resultado.getResponse().getStatus()).isEqualTo(400);
        assertThat(cuerpo(resultado).get("type").asString()).isEqualTo("/problemas/validacion");
    }

    @Test
    void sin_token_responde_401() throws Exception {
        assertThat(mvc.perform(post(RUTA).contentType(MediaType.APPLICATION_JSON).content("{\"mes\":\"2026-11\"}"))
                .andReturn().getResponse().getStatus()).isEqualTo(401);
    }

    /** Los importes conservan sus centavos desde finanzas hasta la respuesta. */
    @Test
    void los_importes_conservan_sus_decimales() throws Exception {
        FINANZAS.ingreso(textoDelToken(ana), NOVIEMBRE, "12345678901234567.10");
        FINANZAS.gasto(textoDelToken(ana), NOVIEMBRE, UUID.randomUUID(), "Mercado", "0.30");

        MvcResult resultado = pedir(ana, "{\"mes\":\"2026-11\"}");

        assertThat(resultado.getResponse().getContentAsString(StandardCharsets.UTF_8)).contains(
                "\"ingresos\":12345678901234567.10", "\"gastos\":0.30", "\"balance\":12345678901234566.80");
    }

    /** Un fallo de finanzas responde 503 sin revelar nada, y el log no guarda ni token ni cifras. */
    @Test
    void si_finanzas_falla_responde_503_sin_revelar_nada(CapturedOutput log) throws Exception {
        FINANZAS.responderSiempre(500, "{\"detail\":\"fallo con 987654.00\"}");

        MvcResult resultado = pedir(ana, "{\"mes\":\"2026-11\"}");

        assertThat(resultado.getResponse().getStatus()).isEqualTo(503);
        assertThat(resultado.getResponse().getContentType()).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        assertThat(cuerpo(resultado).get("type").asString()).isEqualTo("/problemas/dependencia-no-disponible");
        assertThat(resultado.getResponse().getContentAsString(StandardCharsets.UTF_8))
                .doesNotContain("localhost", "dashboard", "987654");
        assertThat(log.toString()).contains("respuesta 500")
                .doesNotContain(textoDelToken(ana), "987654", FINANZAS.direccion());
        verify(redactor, never()).redactar(any());
    }

    private MvcResult pedir(UUID usuario, String json) throws Exception {
        return mvc.perform(post(RUTA).with(tokenDe(usuario))
                .contentType(MediaType.APPLICATION_JSON).content(json)).andReturn();
    }

    /** Texto del token con el que el finanzas falso reconoce a cada usuario. */
    private static String textoDelToken(UUID usuario) {
        return "token-de-" + usuario;
    }

    private static RequestPostProcessor tokenDe(UUID usuario) {
        return jwt().jwt(token -> token.tokenValue(textoDelToken(usuario)).subject(usuario.toString()));
    }

    private static JsonNode cuerpo(MvcResult resultado) throws Exception {
        return JSON.readTree(resultado.getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    private static List<String> campos(JsonNode nodo) {
        List<String> nombres = new ArrayList<>();
        nodo.propertyNames().forEach(nombres::add);
        return nombres;
    }
}
