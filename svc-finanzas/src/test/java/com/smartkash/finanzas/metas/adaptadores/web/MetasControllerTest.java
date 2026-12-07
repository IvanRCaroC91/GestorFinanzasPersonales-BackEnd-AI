package com.smartkash.finanzas.metas.adaptadores.web;

import com.smartkash.finanzas.PruebaConContenedores;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.cfg.JsonNodeFeature;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * Pruebas HTTP de las metas de ahorro contra PostgreSQL real: forma del contrato, cálculo del
 * progreso, retiros que no dejan saldo negativo, aislamiento entre usuarios e idempotencia del
 * aporte.
 */
@SpringBootTest
class MetasControllerTest extends PruebaConContenedores {

    private static final String RUTA = "/api/v1/metas";
    private static final String CLAVE = "Idempotency-Key";
    /** Lee los decimales tal como llegan, sin pasar por double ni quitar ceros finales. */
    private static final JsonMapper JSON = JsonMapper.builder()
            .enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS)
            .disable(JsonNodeFeature.STRIP_TRAILING_BIGDECIMAL_ZEROES)
            .build();
    private static final LocalDate HOY = LocalDate.now(ZoneId.of("America/Bogota"));

    @Autowired
    private WebApplicationContext contexto;

    @Autowired
    private JdbcTemplate jdbc;

    private MockMvc mvc;

    private final UUID ana = UUID.randomUUID();
    private final UUID luis = UUID.randomUUID();

    @BeforeEach
    void preparar() {
        mvc = MockMvcBuilders.webAppContextSetup(contexto).apply(springSecurity()).build();
    }

    // ---------- Seguridad ----------

    @Test
    void sin_token_responde_401() throws Exception {
        assertThat(mvc.perform(get(RUTA)).andReturn().getResponse().getStatus()).isEqualTo(401);
        assertThat(mvc.perform(post(RUTA).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andReturn().getResponse().getStatus()).isEqualTo(401);
    }

    // ---------- Crear ----------

    @Test
    void crear_responde_201_con_la_ubicacion_y_la_meta_en_cero() throws Exception {
        MvcResult resultado = enviar(post(RUTA), ana, meta("Viaje", "6000000", HOY.plusMonths(12)));

        assertThat(resultado.getResponse().getStatus()).isEqualTo(201);
        JsonNode cuerpo = cuerpo(resultado);
        assertThat(resultado.getResponse().getHeader("Location")).isEqualTo(RUTA + "/" + cuerpo.get("id").asString());
        assertThat(campos(cuerpo)).containsExactlyInAnyOrder("id", "nombre", "objetivo", "fechaObjetivo",
                "aportado", "progreso", "aporteMensualRequerido", "estado");
        assertThat(cuerpo.get("nombre").asString()).isEqualTo("Viaje");
        assertThat(decimal(cuerpo, "objetivo")).isEqualTo("6000000.00");
        assertThat(cuerpo.get("fechaObjetivo").asString()).isEqualTo(HOY.plusMonths(12).toString());
        assertThat(decimal(cuerpo, "aportado")).isEqualTo("0.00");
        assertThat(decimal(cuerpo, "progreso")).isEqualTo("0.00");
        assertThat(decimal(cuerpo, "aporteMensualRequerido")).isEqualTo("500000.00");
        assertThat(cuerpo.get("estado").asString()).isEqualTo("ACTIVA");
        assertThat(jdbc.queryForObject("SELECT estado FROM metas WHERE id = ?::uuid", String.class,
                cuerpo.get("id").asString())).isEqualTo("ACTIVA");
    }

    @Test
    void crear_con_fecha_objetivo_pasada_responde_400_con_su_codigo() throws Exception {
        MvcResult resultado = enviar(post(RUTA), ana, meta("Viaje", "100", HOY.minusDays(1)));

        assertThat(resultado.getResponse().getStatus()).isEqualTo(400);
        assertThat(cuerpo(resultado).get("codigo").asString()).isEqualTo("FECHA_OBJETIVO_PASADA");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{\"nombre\":\"\",\"objetivo\":100,\"fechaObjetivo\":\"2099-01-01\"}",
            "{\"nombre\":\"aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa\",\"objetivo\":100,\"fechaObjetivo\":\"2099-01-01\"}",
            "{\"nombre\":\"Viaje\",\"objetivo\":0,\"fechaObjetivo\":\"2099-01-01\"}",
            "{\"nombre\":\"Viaje\",\"objetivo\":10.001,\"fechaObjetivo\":\"2099-01-01\"}",
            "{\"nombre\":\"Viaje\",\"objetivo\":100}",
            "{\"nombre\":\"Viaje\",\"objetivo\":100,\"fechaObjetivo\":\"2099-01-01\",\"aportado\":100}"
    })
    void crear_con_datos_invalidos_o_campos_que_decide_el_servidor_responde_400(String json) throws Exception {
        MvcResult resultado = enviar(post(RUTA), ana, json);

        assertThat(resultado.getResponse().getStatus()).isEqualTo(400);
        assertThat(cuerpo(resultado).get("type").asString()).isEqualTo("/problemas/validacion");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM metas WHERE usuario_ref = ?", Integer.class, ana))
                .isZero();
    }

    // ---------- Listar ----------

    @Test
    void listar_devuelve_solo_las_metas_propias_por_fecha_objetivo_con_lo_aportado_neto() throws Exception {
        String moto = crearMeta(ana, "Moto", "3000000", HOY.plusMonths(10));
        String viaje = crearMeta(ana, "Viaje", "6000000", HOY.plusMonths(2));
        aportar(ana, moto, "APORTE", "1000000", null);
        aportar(ana, moto, "RETIRO", "250000", null);
        crearMeta(luis, "Casa", "90000000", HOY.plusMonths(1));

        JsonNode lista = cuerpo(enviar(get(RUTA), ana, null));

        assertThat(lista).hasSize(2);
        assertThat(lista.get(0).get("id").asString()).isEqualTo(viaje);
        assertThat(lista.get(1).get("id").asString()).isEqualTo(moto);
        assertThat(decimal(lista.get(1), "aportado")).isEqualTo("750000.00");
        assertThat(decimal(lista.get(1), "progreso")).isEqualTo("25.00");
        assertThat(decimal(lista.get(1), "aporteMensualRequerido")).isEqualTo("225000.00");
    }

    @Test
    void listar_sin_metas_devuelve_una_lista_vacia() throws Exception {
        assertThat(cuerpo(enviar(get(RUTA), UUID.randomUUID(), null))).isEmpty();
    }

    // ---------- Aportes y retiros ----------

    @Test
    void un_aporte_responde_201_con_la_meta_recalculada() throws Exception {
        String id = crearMeta(ana, "Viaje", "6000000", HOY.plusMonths(12));

        MvcResult resultado = aportar(ana, id, "APORTE", "1200000", null);

        assertThat(resultado.getResponse().getStatus()).isEqualTo(201);
        JsonNode cuerpo = cuerpo(resultado);
        assertThat(cuerpo.get("id").asString()).isEqualTo(id);
        assertThat(decimal(cuerpo, "aportado")).isEqualTo("1200000.00");
        assertThat(decimal(cuerpo, "progreso")).isEqualTo("20.00");
        assertThat(decimal(cuerpo, "aporteMensualRequerido")).isEqualTo("400000.00");
        assertThat(cuerpo.get("estado").asString()).isEqualTo("ACTIVA");
    }

    @Test
    void el_aporte_que_completa_la_meta_la_deja_cumplida_tambien_en_la_base() throws Exception {
        String id = crearMeta(ana, "Portátil", "1000000", HOY.plusMonths(10));
        assertThat(decimal(cuerpo(aportar(ana, id, "APORTE", "950000", null)), "progreso")).isEqualTo("95.00");

        JsonNode cuerpo = cuerpo(aportar(ana, id, "APORTE", "50000", null));

        assertThat(cuerpo.get("estado").asString()).isEqualTo("CUMPLIDA");
        assertThat(decimal(cuerpo, "progreso")).isEqualTo("100.00");
        assertThat(decimal(cuerpo, "aporteMensualRequerido")).isEqualTo("0.00");
        assertThat(jdbc.queryForObject("SELECT estado FROM metas WHERE id = ?::uuid", String.class, id))
                .isEqualTo("CUMPLIDA");
    }

    @Test
    void un_retiro_mayor_que_lo_aportado_responde_400_y_no_se_guarda() throws Exception {
        String id = crearMeta(ana, "Viaje", "1000000", HOY.plusMonths(5));
        aportar(ana, id, "APORTE", "100000", null);

        MvcResult resultado = aportar(ana, id, "RETIRO", "100000.01", null);

        assertThat(resultado.getResponse().getStatus()).isEqualTo(400);
        assertThat(cuerpo(resultado).get("codigo").asString()).isEqualTo("RETIRO_SUPERA_LO_APORTADO");
        assertThat(aportesDe(id)).isEqualTo(1);
    }

    @Test
    void un_aporte_con_fecha_futura_responde_400_con_su_codigo() throws Exception {
        String id = crearMeta(ana, "Viaje", "1000000", HOY.plusMonths(5));

        MvcResult resultado = enviar(post(RUTA + "/" + id + "/aportes"), ana,
                aporte("APORTE", "100", HOY.plusDays(1)));

        assertThat(resultado.getResponse().getStatus()).isEqualTo(400);
        assertThat(cuerpo(resultado).get("codigo").asString()).isEqualTo("FECHA_FUTURA");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{\"tipo\":\"DONACION\",\"importe\":100,\"fecha\":\"2026-01-01\"}",
            "{\"tipo\":\"APORTE\",\"importe\":0,\"fecha\":\"2026-01-01\"}",
            "{\"tipo\":\"APORTE\",\"importe\":100}",
            "{\"importe\":100,\"fecha\":\"2026-01-01\"}"
    })
    void un_aporte_con_datos_invalidos_responde_400(String json) throws Exception {
        String id = crearMeta(ana, "Viaje", "1000000", HOY.plusMonths(5));

        assertThat(enviar(post(RUTA + "/" + id + "/aportes"), ana, json).getResponse().getStatus()).isEqualTo(400);
        assertThat(aportesDe(id)).isZero();
    }

    @Test
    void aportar_a_una_meta_ajena_o_inexistente_responde_404_sin_tocarla() throws Exception {
        String deLuis = crearMeta(luis, "Casa", "1000000", HOY.plusMonths(5));

        assertThat(aportar(ana, deLuis, "APORTE", "100", null).getResponse().getStatus()).isEqualTo(404);
        assertThat(aportar(ana, UUID.randomUUID().toString(), "APORTE", "100", null).getResponse().getStatus())
                .isEqualTo(404);
        assertThat(aportesDe(deLuis)).isZero();
    }

    // ---------- Idempotencia ----------

    @Test
    void repetir_un_aporte_con_la_misma_clave_devuelve_la_misma_respuesta_sin_duplicarlo() throws Exception {
        String id = crearMeta(ana, "Viaje", "1000000", HOY.plusMonths(5));

        MvcResult primero = aportar(ana, id, "APORTE", "100000", "clave-1");
        MvcResult reintento = aportar(ana, id, "APORTE", "100000.00", "clave-1");

        assertThat(primero.getResponse().getStatus()).isEqualTo(201);
        assertThat(reintento.getResponse().getStatus()).isEqualTo(201);
        assertThat(cuerpo(reintento)).isEqualTo(cuerpo(primero));
        assertThat(aportesDe(id)).isEqualTo(1);
    }

    @Test
    void el_reintento_devuelve_la_respuesta_original_aunque_despues_hubiera_otros_aportes() throws Exception {
        String id = crearMeta(ana, "Viaje", "1000000", HOY.plusMonths(5));
        aportar(ana, id, "APORTE", "100000", "clave-1");
        aportar(ana, id, "APORTE", "50000", null);

        JsonNode reintento = cuerpo(aportar(ana, id, "APORTE", "100000", "clave-1"));

        assertThat(decimal(reintento, "aportado")).isEqualTo("100000.00");
        assertThat(aportesDe(id)).isEqualTo(2);
    }

    @Test
    void la_misma_clave_con_otro_cuerpo_responde_422_y_no_registra_nada() throws Exception {
        String id = crearMeta(ana, "Viaje", "1000000", HOY.plusMonths(5));
        aportar(ana, id, "APORTE", "100000", "clave-1");

        MvcResult resultado = aportar(ana, id, "APORTE", "200000", "clave-1");

        assertThat(resultado.getResponse().getStatus()).isEqualTo(422);
        JsonNode problema = cuerpo(resultado);
        assertThat(problema.get("type").asString()).isEqualTo("/problemas/idempotencia");
        assertThat(problema.get("codigo").asString()).isEqualTo("CLAVE_DE_IDEMPOTENCIA_REUTILIZADA");
        assertThat(aportesDe(id)).isEqualTo(1);
    }

    @Test
    void sin_clave_cada_envio_es_un_aporte_nuevo() throws Exception {
        String id = crearMeta(ana, "Viaje", "1000000", HOY.plusMonths(5));

        aportar(ana, id, "APORTE", "100000", null);
        aportar(ana, id, "APORTE", "100000", null);

        assertThat(aportesDe(id)).isEqualTo(2);
    }

    @Test
    void la_misma_clave_en_otra_meta_es_una_operacion_distinta() throws Exception {
        String viaje = crearMeta(ana, "Viaje", "1000000", HOY.plusMonths(5));
        String moto = crearMeta(ana, "Moto", "1000000", HOY.plusMonths(5));

        assertThat(aportar(ana, viaje, "APORTE", "100", "clave-1").getResponse().getStatus()).isEqualTo(201);
        assertThat(aportar(ana, moto, "APORTE", "100", "clave-1").getResponse().getStatus()).isEqualTo(201);
        assertThat(aportesDe(viaje)).isEqualTo(1);
        assertThat(aportesDe(moto)).isEqualTo(1);
    }

    @Test
    void una_clave_vacia_o_de_mas_de_cien_caracteres_responde_400() throws Exception {
        String id = crearMeta(ana, "Viaje", "1000000", HOY.plusMonths(5));

        assertThat(aportar(ana, id, "APORTE", "100", " ").getResponse().getStatus()).isEqualTo(400);
        assertThat(aportar(ana, id, "APORTE", "100", "k".repeat(101)).getResponse().getStatus()).isEqualTo(400);
        assertThat(aportar(ana, id, "APORTE", "100", "k".repeat(100)).getResponse().getStatus()).isEqualTo(201);
        assertThat(aportesDe(id)).isEqualTo(1);
    }

    // ---------- Ayudas ----------

    private String crearMeta(UUID usuario, String nombre, String objetivo, LocalDate fecha) throws Exception {
        MvcResult resultado = enviar(post(RUTA), usuario, meta(nombre, objetivo, fecha));
        assertThat(resultado.getResponse().getStatus()).isEqualTo(201);
        return cuerpo(resultado).get("id").asString();
    }

    private MvcResult aportar(UUID usuario, String meta, String tipo, String importe, String clave) throws Exception {
        MockHttpServletRequestBuilder solicitud = post(RUTA + "/" + meta + "/aportes");
        if (clave != null) {
            solicitud.header(CLAVE, clave);
        }
        return enviar(solicitud, usuario, aporte(tipo, importe, HOY));
    }

    private MvcResult enviar(MockHttpServletRequestBuilder solicitud, UUID usuario, String json) throws Exception {
        solicitud.with(tokenDe(usuario));
        if (json != null) {
            solicitud.contentType(MediaType.APPLICATION_JSON).content(json);
        }
        return mvc.perform(solicitud).andReturn();
    }

    private int aportesDe(String meta) {
        Integer total = jdbc.queryForObject("SELECT count(*) FROM aportes_meta WHERE meta_id = ?::uuid",
                Integer.class, meta);
        return total == null ? 0 : total;
    }

    private static String meta(String nombre, String objetivo, LocalDate fecha) {
        return """
                {"nombre":"%s","objetivo":%s,"fechaObjetivo":"%s"}""".formatted(nombre, objetivo, fecha);
    }

    private static String aporte(String tipo, String importe, LocalDate fecha) {
        return """
                {"tipo":"%s","importe":%s,"fecha":"%s"}""".formatted(tipo, importe, fecha);
    }

    private static RequestPostProcessor tokenDe(UUID usuario) {
        return jwt().jwt(token -> token.subject(usuario.toString()));
    }

    private static JsonNode cuerpo(MvcResult resultado) throws Exception {
        return JSON.readTree(resultado.getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    /** Devuelve el decimal tal cual viene en el JSON, con su escala. */
    private static String decimal(JsonNode nodo, String campo) {
        BigDecimal valor = nodo.get(campo).decimalValue();
        return valor.toPlainString();
    }

    private static List<String> campos(JsonNode nodo) {
        List<String> nombres = new ArrayList<>();
        nodo.propertyNames().forEach(nombres::add);
        return nombres;
    }
}
