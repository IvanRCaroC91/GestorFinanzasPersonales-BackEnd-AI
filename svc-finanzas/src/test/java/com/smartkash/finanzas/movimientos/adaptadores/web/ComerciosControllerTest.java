package com.smartkash.finanzas.movimientos.adaptadores.web;

import com.smartkash.finanzas.PruebaConContenedores;
import com.smartkash.finanzas.movimientos.dominio.Movimiento;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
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

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * Pruebas HTTP de {@code /api/v1/comercios} contra PostgreSQL real: listado del dueño,
 * cambio de la categoría por defecto, conflictos de versión y aislamiento entre personas.
 */
@SpringBootTest
class ComerciosControllerTest extends PruebaConContenedores {

    private static final String RUTA = "/api/v1/comercios";
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final LocalDate AYER = LocalDate.now(Movimiento.ZONA_CONTABLE).minusDays(1);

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
    void sin_token_responde_401() throws Exception {
        assertThat(mvc.perform(get(RUTA)).andReturn().getResponse().getStatus()).isEqualTo(401);
        assertThat(mvc.perform(patch(RUTA + "/" + UUID.randomUUID()).contentType(MediaType.APPLICATION_JSON)
                .content(cambio(UUID.randomUUID(), 0))).andReturn().getResponse().getStatus()).isEqualTo(401);
    }

    // ---------- Listar ----------

    @Test
    void lista_solo_los_comercios_del_dueno_ordenados_por_nombre_con_los_campos_del_contrato() throws Exception {
        UUID ana = UUID.randomUUID();
        UUID mercado = categoria(ana, "GASTO", "Mercado");
        String exito = comercioDe(ana, "Éxito", mercado);
        String d1 = comercioDe(ana, "d1", mercado);
        String ara = comercioDe(ana, "Ara", mercado);
        UUID luis = UUID.randomUUID();
        comercioDe(luis, "Olímpica", categoria(luis, "GASTO", "Mercado"));

        MvcResult resultado = listar(ana, null);

        assertThat(resultado.getResponse().getStatus()).isEqualTo(200);
        JsonNode comercios = cuerpo(resultado);
        assertThat(ids(comercios)).containsExactly(ara, d1, exito);
        assertThat(campos(comercios.get(0))).containsExactlyInAnyOrder("id", "nombre", "categoriaId", "version");
        assertThat(comercios.get(0).get("nombre").asString()).isEqualTo("Ara");
        assertThat(comercios.get(0).get("categoriaId").asString()).isEqualTo(mercado.toString());
        assertThat(comercios.get(0).get("version").asLong()).isZero();
    }

    @Test
    void filtra_por_texto_sin_distinguir_mayusculas() throws Exception {
        UUID ana = UUID.randomUUID();
        UUID mercado = categoria(ana, "GASTO", "Mercado");
        String exito = comercioDe(ana, "Éxito Calle 80", mercado);
        comercioDe(ana, "D1", mercado);

        assertThat(ids(cuerpo(listar(ana, "éXITO")))).containsExactly(exito);
        assertThat(ids(cuerpo(listar(ana, "zzz")))).isEmpty();
    }

    @Test
    void un_texto_de_mas_de_cien_caracteres_responde_400() throws Exception {
        MvcResult resultado = listar(UUID.randomUUID(), "x".repeat(101));

        assertThat(resultado.getResponse().getStatus()).isEqualTo(400);
        assertThat(erroresPorCampo(cuerpo(resultado)))
                .containsExactly("texto: El texto admite como máximo 100 caracteres");
    }

    @Test
    void con_mes_incluye_el_gasto_y_las_compras_del_mes_de_cada_comercio() throws Exception {
        UUID ana = UUID.randomUUID();
        UUID mercado = categoria(ana, "GASTO", "Mercado");
        YearMonth mes = YearMonth.now(Movimiento.ZONA_CONTABLE).minusMonths(1);
        registrarGasto(ana, "Éxito", mercado, mes.atDay(3), "1000");
        registrarGasto(ana, "Éxito", null, mes.atDay(10), "500.50");
        registrarGasto(ana, "Éxito", null, mes.minusMonths(1).atDay(10), "9000");
        String anulado = cuerpo(registrarGasto(ana, "Éxito", null, mes.atDay(11), "7000")).get("id").asString();
        jdbc.update("UPDATE movimientos SET estado = 'ANULADO', motivo_anulacion = 'Prueba' WHERE id = ?",
                UUID.fromString(anulado));
        registrarGasto(ana, "D1", mercado, mes.minusMonths(1).atDay(10), "3000");

        MvcResult resultado = mvc.perform(get(RUTA).with(tokenDe(ana)).param("mes", mes.toString())).andReturn();

        assertThat(resultado.getResponse().getStatus()).isEqualTo(200);
        JsonNode comercios = cuerpo(resultado);
        assertThat(comercios).hasSize(2);
        assertThat(campos(comercios.get(0))).containsExactlyInAnyOrder(
                "id", "nombre", "categoriaId", "version", "totalMes", "numeroMovimientos");
        assertThat(comercios.get(0).get("nombre").asString()).isEqualTo("D1");
        assertThat(comercios.get(0).get("numeroMovimientos").asInt()).isZero();
        assertThat(comercios.get(1).get("nombre").asString()).isEqualTo("Éxito");
        assertThat(comercios.get(1).get("numeroMovimientos").asInt()).isEqualTo(2);
        assertThat(resultado.getResponse().getContentAsString(StandardCharsets.UTF_8))
                .contains("\"totalMes\":0.00").contains("\"totalMes\":1500.50");
    }

    @Test
    void un_mes_mal_escrito_responde_400() throws Exception {
        MvcResult resultado = mvc.perform(get(RUTA).with(tokenDe(UUID.randomUUID())).param("mes", "2026-13"))
                .andReturn();

        assertThat(resultado.getResponse().getStatus()).isEqualTo(400);
    }

    // ---------- Cambiar la categoría por defecto ----------

    @Test
    void cambia_la_categoria_sube_la_version_y_no_reescribe_los_gastos_anteriores() throws Exception {
        UUID ana = UUID.randomUUID();
        UUID mercado = categoria(ana, "GASTO", "Mercado");
        UUID aseo = categoria(ana, "GASTO", "Aseo");
        String id = comercioDe(ana, "Éxito", mercado);

        MvcResult resultado = cambiar(ana, id, cambio(aseo, 0));

        assertThat(resultado.getResponse().getStatus()).isEqualTo(200);
        JsonNode comercio = cuerpo(resultado);
        assertThat(comercio.get("categoriaId").asString()).isEqualTo(aseo.toString());
        assertThat(comercio.get("version").asLong()).isEqualTo(1);
        assertThat(fila(id)).containsEntry("categoria_id", aseo).containsEntry("version", 1L);
        assertThat(categoriasDeLineas(ana)).containsOnly(mercado);

        JsonNode nuevoGasto = cuerpo(registrarGasto(ana, "Éxito", null));
        assertThat(nuevoGasto.get("lineas").get(0).get("categoriaId").asString()).isEqualTo(aseo.toString());
    }

    @Test
    void una_version_desactualizada_responde_409_sin_pisar_el_cambio_anterior() throws Exception {
        UUID ana = UUID.randomUUID();
        UUID mercado = categoria(ana, "GASTO", "Mercado");
        UUID aseo = categoria(ana, "GASTO", "Aseo");
        String id = comercioDe(ana, "Éxito", mercado);
        assertThat(cambiar(ana, id, cambio(aseo, 0)).getResponse().getStatus()).isEqualTo(200);

        MvcResult resultado = cambiar(ana, id, cambio(mercado, 0));

        assertThat(resultado.getResponse().getStatus()).isEqualTo(409);
        JsonNode error = cuerpo(resultado);
        assertThat(error.get("type").asString()).isEqualTo("/problemas/conflicto");
        assertThat(error.get("codigo").asString()).isEqualTo("VERSION_DESACTUALIZADA");
        assertThat(fila(id)).containsEntry("categoria_id", aseo).containsEntry("version", 1L);
    }

    @Test
    void una_categoria_de_ingreso_responde_400_con_su_codigo() throws Exception {
        UUID ana = UUID.randomUUID();
        UUID mercado = categoria(ana, "GASTO", "Mercado");
        String id = comercioDe(ana, "Éxito", mercado);

        MvcResult resultado = cambiar(ana, id, cambio(categoria(ana, "INGRESO", "Salario"), 0));

        assertThat(resultado.getResponse().getStatus()).isEqualTo(400);
        assertThat(cuerpo(resultado).get("codigo").asString()).isEqualTo("CATEGORIA_NO_ES_DE_GASTO");
        assertThat(fila(id)).containsEntry("categoria_id", mercado).containsEntry("version", 0L);
    }

    @Test
    void una_categoria_ajena_responde_404() throws Exception {
        UUID ana = UUID.randomUUID();
        UUID mercado = categoria(ana, "GASTO", "Mercado");
        String id = comercioDe(ana, "Éxito", mercado);
        UUID deLuis = categoria(UUID.randomUUID(), "GASTO", "Aseo");

        MvcResult resultado = cambiar(ana, id, cambio(deLuis, 0));

        assertThat(resultado.getResponse().getStatus()).isEqualTo(404);
        assertThat(cuerpo(resultado).get("detail").asString()).isEqualTo("No encontramos esa categoría.");
        assertThat(fila(id)).containsEntry("categoria_id", mercado);
    }

    @Test
    void un_comercio_ajeno_responde_404_igual_que_uno_inexistente_y_queda_intacto() throws Exception {
        UUID ana = UUID.randomUUID();
        UUID luis = UUID.randomUUID();
        UUID ropa = categoria(luis, "GASTO", "Ropa");
        String deLuis = comercioDe(luis, "Éxito", ropa);
        UUID aseo = categoria(ana, "GASTO", "Aseo");

        MvcResult ajeno = cambiar(ana, deLuis, cambio(aseo, 0));
        MvcResult inexistente = cambiar(ana, UUID.randomUUID().toString(), cambio(aseo, 0));

        assertThat(ajeno.getResponse().getStatus()).isEqualTo(404);
        assertThat(cuerpo(ajeno).get("detail").asString()).isEqualTo("No encontramos ese comercio.");
        assertThat(sinInstancia(cuerpo(ajeno)).toString()).doesNotContain(deLuis);
        assertThat(sinInstancia(cuerpo(inexistente))).isEqualTo(sinInstancia(cuerpo(ajeno)));
        assertThat(fila(deLuis)).containsEntry("usuario_ref", luis).containsEntry("categoria_id", ropa);
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', textBlock = """
            sin categoria    | {"version": 0}                           | categoriaId: La categoría es obligatoria
            sin version      | {"categoriaId": "CAT"}                   | version: La versión es obligatoria
            version negativa | {"categoriaId": "CAT", "version": -1}    | version: La versión no puede ser negativa
            """)
    void un_cambio_invalido_responde_400_sin_cambiar_nada(String caso, String json, String error) throws Exception {
        UUID ana = UUID.randomUUID();
        UUID mercado = categoria(ana, "GASTO", "Mercado");
        String id = comercioDe(ana, "Éxito", mercado);

        MvcResult resultado = cambiar(ana, id, json.replace("CAT", categoria(ana, "GASTO", "Aseo").toString()));

        assertThat(resultado.getResponse().getStatus()).isEqualTo(400);
        assertThat(erroresPorCampo(cuerpo(resultado))).containsExactly(error);
        assertThat(fila(id)).containsEntry("categoria_id", mercado).containsEntry("version", 0L);
    }

    @Test
    void cambiar_el_nombre_no_esta_permitido() throws Exception {
        UUID ana = UUID.randomUUID();
        UUID mercado = categoria(ana, "GASTO", "Mercado");
        String id = comercioDe(ana, "Éxito", mercado);

        MvcResult resultado = cambiar(ana, id,
                "{\"categoriaId\": \"%s\", \"version\": 0, \"nombre\": \"Otro\"}".formatted(mercado));

        assertThat(resultado.getResponse().getStatus()).isEqualTo(400);
        assertThat(cuerpo(resultado).get("detail").asString())
                .isEqualTo("La solicitud contiene un campo que no está permitido.");
        assertThat(fila(id)).containsEntry("nombre", "Éxito");
    }

    // ---------- Ayudas ----------

    private MvcResult listar(UUID usuario, String texto) throws Exception {
        var peticion = get(RUTA).with(tokenDe(usuario));
        if (texto != null) {
            peticion.param("texto", texto);
        }
        return mvc.perform(peticion).andReturn();
    }

    private MvcResult cambiar(UUID usuario, String id, String json) throws Exception {
        return mvc.perform(patch(RUTA + "/" + id).with(tokenDe(usuario))
                .contentType(MediaType.APPLICATION_JSON).content(json)).andReturn();
    }

    /** Crea el comercio como lo haría la persona: registrando su primera compra. */
    private String comercioDe(UUID usuario, String nombre, UUID categoria) throws Exception {
        MvcResult resultado = registrarGasto(usuario, nombre, categoria);
        assertThat(resultado.getResponse().getStatus()).isEqualTo(201);
        return cuerpo(resultado).get("comercioId").asString();
    }

    private MvcResult registrarGasto(UUID usuario, String comercio, UUID categoria) throws Exception {
        return registrarGasto(usuario, comercio, categoria, AYER, "1000");
    }

    private MvcResult registrarGasto(UUID usuario, String comercio, UUID categoria, LocalDate fecha, String valor)
            throws Exception {
        String categoriaComercio = categoria == null ? "" : ", \"categoriaComercioId\": \"" + categoria + "\"";
        String json = """
                {"tipo": "GASTO", "fecha": "%s", "comercio": "%s"%s,
                 "lineas": [{"descripcion": "Producto", "valorTotal": %s}]}
                """.formatted(fecha, comercio, categoriaComercio, valor);
        return mvc.perform(post("/api/v1/movimientos").with(tokenDe(usuario))
                .contentType(MediaType.APPLICATION_JSON).content(json)).andReturn();
    }

    private static String cambio(UUID categoria, long version) {
        return "{\"categoriaId\": \"%s\", \"version\": %d}".formatted(categoria, version);
    }

    private UUID categoria(UUID usuario, String tipo, String nombre) {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO categorias (id, usuario_ref, tipo, nombre) VALUES (?, ?, ?, ?)",
                id, usuario, tipo, nombre);
        return id;
    }

    private Map<String, Object> fila(String id) {
        return jdbc.queryForMap("SELECT usuario_ref, nombre, categoria_id, version FROM comercios WHERE id = ?",
                UUID.fromString(id));
    }

    private List<UUID> categoriasDeLineas(UUID usuario) {
        return jdbc.queryForList("SELECT categoria_id FROM lineas_movimiento WHERE usuario_ref = ?",
                UUID.class, usuario);
    }

    private static RequestPostProcessor tokenDe(UUID usuario) {
        return jwt().jwt(token -> token.subject(usuario.toString()));
    }

    private static JsonNode cuerpo(MvcResult resultado) throws Exception {
        return JSON.readTree(resultado.getResponse().getContentAsString(StandardCharsets.UTF_8));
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
