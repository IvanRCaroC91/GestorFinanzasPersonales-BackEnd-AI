package com.smartkash.finanzas.presupuestos.adaptadores.web;

import com.smartkash.finanzas.PruebaConContenedores;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * Pruebas HTTP de {@code /api/v1/presupuestos} contra PostgreSQL real: seguridad, propietario,
 * validación, reglas de negocio, conflictos y forma del JSON.
 */
@SpringBootTest
class PresupuestosControllerTest extends PruebaConContenedores {

    private static final String RUTA = "/api/v1/presupuestos";
    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Autowired
    private WebApplicationContext contexto;

    @Autowired
    private JdbcTemplate jdbc;

    private MockMvc mvc;

    @BeforeEach
    void preparar() {
        mvc = MockMvcBuilders.webAppContextSetup(contexto).apply(springSecurity()).build();
    }

    // ---------- Seguridad ----------

    @Test
    void sin_token_responde_401_en_todas_las_operaciones() throws Exception {
        String id = UUID.randomUUID().toString();

        assertThat(mvc.perform(get(RUTA).param("mes", "2026-12")).andReturn().getResponse().getStatus())
                .isEqualTo(401);
        assertThat(mvc.perform(post(RUTA).contentType(MediaType.APPLICATION_JSON)
                .content(cuerpo(UUID.randomUUID(), "2026-12", "100"))).andReturn().getResponse().getStatus())
                .isEqualTo(401);
        assertThat(mvc.perform(patch(RUTA + "/" + id).contentType(MediaType.APPLICATION_JSON)
                .content("{\"limite\": 10, \"version\": 0}")).andReturn().getResponse().getStatus())
                .isEqualTo(401);
        assertThat(mvc.perform(delete(RUTA + "/" + id)).andReturn().getResponse().getStatus())
                .isEqualTo(401);
    }

    // ---------- Crear ----------

    @Test
    void crea_y_responde_201_con_ubicacion_y_los_campos_del_contrato() throws Exception {
        UUID ana = UUID.randomUUID();
        UUID mercado = categoria(ana, "GASTO", "Mercado");

        MvcResult resultado = crear(ana, cuerpo(mercado, "2026-12", "250000"));

        assertThat(resultado.getResponse().getStatus()).isEqualTo(201);
        JsonNode presupuesto = cuerpo(resultado);
        assertThat(campos(presupuesto)).containsExactlyInAnyOrder("id", "categoriaId", "mes", "limite", "version");
        String id = presupuesto.get("id").asString();
        assertThat(resultado.getResponse().getHeader(HttpHeaders.LOCATION)).isEqualTo(RUTA + "/" + id);
        assertThat(presupuesto.get("categoriaId").asString()).isEqualTo(mercado.toString());
        assertThat(presupuesto.get("mes").asString()).isEqualTo("2026-12");
        assertThat(presupuesto.get("limite").isNumber()).isTrue();
        assertThat(texto(resultado)).contains("\"limite\":250000.00");
        assertThat(presupuesto.get("version").asLong()).isZero();

        Map<String, Object> fila = fila(id);
        assertThat(fila.get("usuario_ref")).isEqualTo(ana);
        assertThat(fila.get("mes")).isEqualTo(java.sql.Date.valueOf(LocalDate.of(2026, 12, 1)));
        assertThat(fila.get("limite")).isEqualTo(new BigDecimal("250000.00"));
    }

    @Test
    void un_presupuesto_repetido_para_la_misma_categoria_y_mes_responde_409() throws Exception {
        UUID ana = UUID.randomUUID();
        UUID mercado = categoria(ana, "GASTO", "Mercado");
        assertThat(crear(ana, cuerpo(mercado, "2026-12", "100")).getResponse().getStatus()).isEqualTo(201);

        MvcResult repetido = crear(ana, cuerpo(mercado, "2026-12", "200"));

        assertThat(repetido.getResponse().getStatus()).isEqualTo(409);
        assertThat(repetido.getResponse().getContentType()).startsWith(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        JsonNode error = cuerpo(repetido);
        assertThat(error.get("type").asString()).isEqualTo("/problemas/conflicto");
        assertThat(error.get("codigo").asString()).isEqualTo("PRESUPUESTO_DUPLICADO");
        assertThat(error.get("detail").asString()).isEqualTo("Ya tienes un presupuesto para esa categoría y ese mes.");
        assertThat(presupuestosDe(ana)).isEqualTo(1);

        assertThat(crear(ana, cuerpo(mercado, "2027-01", "100")).getResponse().getStatus()).isEqualTo(201);
    }

    @Test
    void una_categoria_ajena_y_una_inexistente_responden_el_mismo_404() throws Exception {
        UUID ana = UUID.randomUUID();
        UUID deLuis = categoria(UUID.randomUUID(), "GASTO", "Mercado");

        MvcResult ajena = crear(ana, cuerpo(deLuis, "2026-12", "100"));
        MvcResult inexistente = crear(ana, cuerpo(UUID.randomUUID(), "2026-12", "100"));

        assertThat(ajena.getResponse().getStatus()).isEqualTo(404);
        assertThat(cuerpo(ajena).get("type").asString()).isEqualTo("/problemas/no-encontrado");
        assertThat(cuerpo(ajena).get("detail").asString()).isEqualTo("No encontramos esa categoría.");
        assertThat(inexistente.getResponse().getStatus()).isEqualTo(404);
        assertThat(sinInstancia(cuerpo(inexistente))).isEqualTo(sinInstancia(cuerpo(ajena)));
        assertThat(presupuestosDe(ana)).isZero();
    }

    @Test
    void una_categoria_de_ingreso_responde_400_con_su_codigo() throws Exception {
        UUID ana = UUID.randomUUID();
        UUID salario = categoria(ana, "INGRESO", "Salario");

        MvcResult resultado = crear(ana, cuerpo(salario, "2026-12", "100"));

        assertThat(resultado.getResponse().getStatus()).isEqualTo(400);
        JsonNode error = cuerpo(resultado);
        assertThat(error.get("type").asString()).isEqualTo("/problemas/regla-negocio");
        assertThat(error.get("codigo").asString()).isEqualTo("CATEGORIA_NO_ES_DE_GASTO");
        assertThat(error.get("detail").asString()).isEqualTo("Solo se pueden presupuestar categorías de gasto.");
        assertThat(presupuestosDe(ana)).isZero();
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', textBlock = """
            limite cero        | {"categoriaId": "CAT", "mes": "2026-12", "limite": 0}     | limite: El límite debe ser mayor que cero
            limite negativo    | {"categoriaId": "CAT", "mes": "2026-12", "limite": -5}    | limite: El límite debe ser mayor que cero
            tres decimales     | {"categoriaId": "CAT", "mes": "2026-12", "limite": 1.505} | limite: El límite admite como máximo 12 dígitos enteros y 2 decimales
            sin categoria      | {"mes": "2026-12", "limite": 10}                          | categoriaId: La categoría es obligatoria
            sin mes            | {"categoriaId": "CAT", "limite": 10}                      | mes: El mes es obligatorio
            sin limite         | {"categoriaId": "CAT", "mes": "2026-12"}                  | limite: El límite es obligatorio
            """)
    void un_dato_fuera_de_las_reglas_responde_400_sin_crear_nada(
            String caso, String json, String error) throws Exception {
        UUID ana = UUID.randomUUID();
        UUID mercado = categoria(ana, "GASTO", "Mercado");

        MvcResult resultado = crear(ana, json.replace("CAT", mercado.toString()));

        assertThat(resultado.getResponse().getStatus()).isEqualTo(400);
        assertThat(cuerpo(resultado).get("type").asString()).isEqualTo("/problemas/validacion");
        assertThat(erroresPorCampo(cuerpo(resultado))).containsExactly(error);
        assertThat(presupuestosDe(ana)).isZero();
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {
            "{\"categoriaId\": \"CAT\", \"mes\": \"2026-13\", \"limite\": 10}",
            "{\"categoriaId\": \"CAT\", \"mes\": \"diciembre\", \"limite\": 10}",
            "{\"categoriaId\": \"CAT\", \"mes\": \"2026-12\", \"limite\": 10, \"usuarioId\": \"OTRO\"}"})
    void un_cuerpo_ilegible_o_con_campos_no_admitidos_responde_400(String json) throws Exception {
        UUID ana = UUID.randomUUID();
        UUID victima = UUID.randomUUID();
        UUID mercado = categoria(ana, "GASTO", "Mercado");

        MvcResult resultado = crear(ana, json.replace("CAT", mercado.toString()).replace("OTRO", victima.toString()));

        assertThat(resultado.getResponse().getStatus()).isEqualTo(400);
        assertThat(resultado.getResponse().getContentType()).startsWith(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        assertThat(presupuestosDe(ana)).isZero();
        assertThat(presupuestosDe(victima)).isZero();
    }

    // ---------- Listar ----------

    @Test
    void lista_solo_los_presupuestos_del_dueno_en_el_mes_pedido() throws Exception {
        UUID ana = UUID.randomUUID();
        UUID luis = UUID.randomUUID();
        UUID mercado = categoria(ana, "GASTO", "Mercado");
        UUID ropa = categoria(ana, "GASTO", "Ropa");
        String diciembre = idDe(crear(ana, cuerpo(mercado, "2026-12", "100")));
        String ropaDiciembre = idDe(crear(ana, cuerpo(ropa, "2026-12", "50")));
        crear(ana, cuerpo(mercado, "2027-01", "100"));
        crear(luis, cuerpo(categoria(luis, "GASTO", "Mercado"), "2026-12", "999"));

        MvcResult resultado = listar(ana, "2026-12");

        assertThat(resultado.getResponse().getStatus()).isEqualTo(200);
        assertThat(ids(cuerpo(resultado))).containsExactlyInAnyOrder(diciembre, ropaDiciembre);
        assertThat(ids(cuerpo(listar(luis, "2027-01")))).isEmpty();
    }

    @Test
    void listar_sin_mes_o_con_un_mes_mal_escrito_responde_400() throws Exception {
        UUID ana = UUID.randomUUID();

        MvcResult sinMes = mvc.perform(get(RUTA).with(tokenDe(ana))).andReturn();
        MvcResult malEscrito = listar(ana, "2026-13");

        assertThat(sinMes.getResponse().getStatus()).isEqualTo(400);
        assertThat(sinMes.getResponse().getContentType()).startsWith(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        assertThat(malEscrito.getResponse().getStatus()).isEqualTo(400);
        assertThat(malEscrito.getResponse().getContentType()).startsWith(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
    }

    // ---------- Cambiar el límite ----------

    @Test
    void cambia_el_limite_y_sube_la_version() throws Exception {
        UUID ana = UUID.randomUUID();
        String id = idDe(crear(ana, cuerpo(categoria(ana, "GASTO", "Mercado"), "2026-12", "100")));

        MvcResult resultado = cambiar(ana, id, "{\"limite\": 150.5, \"version\": 0}");

        assertThat(resultado.getResponse().getStatus()).isEqualTo(200);
        assertThat(texto(resultado)).contains("\"limite\":150.50");
        assertThat(cuerpo(resultado).get("version").asLong()).isEqualTo(1);
        assertThat(fila(id)).containsEntry("limite", new BigDecimal("150.50")).containsEntry("version", 1L);
    }

    @Test
    void el_mismo_limite_no_sube_la_version() throws Exception {
        UUID ana = UUID.randomUUID();
        String id = idDe(crear(ana, cuerpo(categoria(ana, "GASTO", "Mercado"), "2026-12", "100")));

        MvcResult resultado = cambiar(ana, id, "{\"limite\": 100.00, \"version\": 0}");

        assertThat(resultado.getResponse().getStatus()).isEqualTo(200);
        assertThat(cuerpo(resultado).get("version").asLong()).isZero();
        assertThat(fila(id)).containsEntry("version", 0L);
    }

    @Test
    void una_version_desactualizada_responde_409_sin_pisar_el_cambio_anterior() throws Exception {
        UUID ana = UUID.randomUUID();
        String id = idDe(crear(ana, cuerpo(categoria(ana, "GASTO", "Mercado"), "2026-12", "100")));
        assertThat(cambiar(ana, id, "{\"limite\": 200, \"version\": 0}").getResponse().getStatus()).isEqualTo(200);

        MvcResult resultado = cambiar(ana, id, "{\"limite\": 300, \"version\": 0}");

        assertThat(resultado.getResponse().getStatus()).isEqualTo(409);
        assertThat(cuerpo(resultado).get("codigo").asString()).isEqualTo("VERSION_DESACTUALIZADA");
        assertThat(fila(id)).containsEntry("limite", new BigDecimal("200.00")).containsEntry("version", 1L);
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', textBlock = """
            sin version      | {"limite": 10}                  | version: La versión es obligatoria
            version negativa | {"limite": 10, "version": -1}   | version: La versión no puede ser negativa
            limite cero      | {"limite": 0, "version": 0}     | limite: El límite debe ser mayor que cero
            sin limite       | {"version": 0}                  | limite: El límite es obligatorio
            """)
    void un_cambio_invalido_responde_400_sin_cambiar_nada(String caso, String json, String error) throws Exception {
        UUID ana = UUID.randomUUID();
        String id = idDe(crear(ana, cuerpo(categoria(ana, "GASTO", "Mercado"), "2026-12", "100")));

        MvcResult resultado = cambiar(ana, id, json);

        assertThat(resultado.getResponse().getStatus()).isEqualTo(400);
        assertThat(erroresPorCampo(cuerpo(resultado))).containsExactly(error);
        assertThat(fila(id)).containsEntry("limite", new BigDecimal("100.00")).containsEntry("version", 0L);
    }

    @Test
    void cambiar_la_categoria_o_el_mes_no_esta_permitido() throws Exception {
        UUID ana = UUID.randomUUID();
        String id = idDe(crear(ana, cuerpo(categoria(ana, "GASTO", "Mercado"), "2026-12", "100")));

        MvcResult resultado = cambiar(ana, id, "{\"limite\": 10, \"version\": 0, \"mes\": \"2027-01\"}");

        assertThat(resultado.getResponse().getStatus()).isEqualTo(400);
        assertThat(cuerpo(resultado).get("detail").asString())
                .isEqualTo("La solicitud contiene un campo que no está permitido.");
        assertThat(fila(id)).containsEntry("version", 0L);
    }

    // ---------- Eliminar ----------

    @Test
    void elimina_y_responde_204_sin_cuerpo() throws Exception {
        UUID ana = UUID.randomUUID();
        String id = idDe(crear(ana, cuerpo(categoria(ana, "GASTO", "Mercado"), "2026-12", "100")));

        MvcResult resultado = eliminar(ana, id);

        assertThat(resultado.getResponse().getStatus()).isEqualTo(204);
        assertThat(texto(resultado)).isEmpty();
        assertThat(presupuestosDe(ana)).isZero();
        assertThat(eliminar(ana, id).getResponse().getStatus()).isEqualTo(404);
    }

    // ---------- Aislamiento entre personas ----------

    @Test
    void un_presupuesto_ajeno_responde_404_igual_que_uno_inexistente_y_queda_intacto() throws Exception {
        UUID ana = UUID.randomUUID();
        UUID luis = UUID.randomUUID();
        String deLuis = idDe(crear(luis, cuerpo(categoria(luis, "GASTO", "Mercado"), "2026-12", "100")));
        String inexistente = UUID.randomUUID().toString();

        MvcResult cambiarAjeno = cambiar(ana, deLuis, "{\"limite\": 1, \"version\": 0}");
        MvcResult cambiarInexistente = cambiar(ana, inexistente, "{\"limite\": 1, \"version\": 0}");
        MvcResult eliminarAjeno = eliminar(ana, deLuis);

        assertThat(cambiarAjeno.getResponse().getStatus()).isEqualTo(404);
        assertThat(cuerpo(cambiarAjeno).get("detail").asString()).isEqualTo("No encontramos ese presupuesto.");
        assertThat(sinInstancia(cuerpo(cambiarAjeno)).toString()).doesNotContain(deLuis);
        assertThat(sinInstancia(cuerpo(cambiarInexistente))).isEqualTo(sinInstancia(cuerpo(cambiarAjeno)));
        assertThat(eliminarAjeno.getResponse().getStatus()).isEqualTo(404);
        assertThat(sinInstancia(cuerpo(eliminarAjeno))).isEqualTo(sinInstancia(cuerpo(cambiarAjeno)));
        assertThat(fila(deLuis)).containsEntry("usuario_ref", luis)
                .containsEntry("limite", new BigDecimal("100.00")).containsEntry("version", 0L);
    }

    @Test
    void un_identificador_que_no_es_uuid_responde_400() throws Exception {
        MvcResult resultado = eliminar(UUID.randomUUID(), "no-es-un-uuid");

        assertThat(resultado.getResponse().getStatus()).isEqualTo(400);
    }

    // ---------- Ayudas ----------

    private MvcResult crear(UUID usuario, String json) throws Exception {
        return mvc.perform(post(RUTA).with(tokenDe(usuario))
                .contentType(MediaType.APPLICATION_JSON).content(json)).andReturn();
    }

    private MvcResult listar(UUID usuario, String mes) throws Exception {
        return mvc.perform(get(RUTA).with(tokenDe(usuario)).param("mes", mes)).andReturn();
    }

    private MvcResult cambiar(UUID usuario, String id, String json) throws Exception {
        return mvc.perform(patch(RUTA + "/" + id).with(tokenDe(usuario))
                .contentType(MediaType.APPLICATION_JSON).content(json)).andReturn();
    }

    private MvcResult eliminar(UUID usuario, String id) throws Exception {
        return mvc.perform(delete(RUTA + "/" + id).with(tokenDe(usuario))).andReturn();
    }

    private static String cuerpo(UUID categoriaId, String mes, String limite) {
        return "{\"categoriaId\": \"%s\", \"mes\": \"%s\", \"limite\": %s}".formatted(categoriaId, mes, limite);
    }

    private UUID categoria(UUID usuario, String tipo, String nombre) {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO categorias (id, usuario_ref, tipo, nombre) VALUES (?, ?, ?, ?)",
                id, usuario, tipo, nombre);
        return id;
    }

    private Map<String, Object> fila(String id) {
        return jdbc.queryForMap(
                "SELECT usuario_ref, categoria_id, mes, limite, version FROM presupuestos WHERE id = ?",
                UUID.fromString(id));
    }

    private int presupuestosDe(UUID usuario) {
        return jdbc.queryForObject("SELECT count(*) FROM presupuestos WHERE usuario_ref = ?", Integer.class, usuario);
    }

    private static RequestPostProcessor tokenDe(UUID usuario) {
        return jwt().jwt(token -> token.subject(usuario.toString()));
    }

    private static String idDe(MvcResult resultado) throws Exception {
        return cuerpo(resultado).get("id").asString();
    }

    private static String texto(MvcResult resultado) throws Exception {
        return resultado.getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    private static JsonNode cuerpo(MvcResult resultado) throws Exception {
        return JSON.readTree(texto(resultado));
    }

    private static JsonNode sinInstancia(JsonNode error) {
        ObjectNode copia = (ObjectNode) error.deepCopy();
        copia.remove("instance");
        return copia;
    }

    private static List<String> ids(JsonNode lista) {
        List<String> ids = new ArrayList<>();
        lista.forEach(nodo -> ids.add(nodo.get("id").asString()));
        return ids;
    }

    private static List<String> campos(JsonNode nodo) {
        List<String> campos = new ArrayList<>();
        nodo.propertyNames().forEach(campos::add);
        return campos;
    }

    private static List<String> erroresPorCampo(JsonNode error) {
        List<String> errores = new ArrayList<>();
        error.get("errores").forEach(e -> errores.add(e.get("campo").asString() + ": " + e.get("mensaje").asString()));
        return errores;
    }
}
