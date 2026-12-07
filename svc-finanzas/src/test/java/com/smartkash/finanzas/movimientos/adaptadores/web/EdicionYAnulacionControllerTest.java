package com.smartkash.finanzas.movimientos.adaptadores.web;

import com.smartkash.finanzas.EnParalelo;
import com.smartkash.finanzas.PruebaConContenedores;
import com.smartkash.finanzas.movimientos.dominio.Movimiento;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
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
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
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
 * Pruebas HTTP de la edición ({@code PATCH /api/v1/movimientos/{id}}) y la anulación
 * ({@code POST /api/v1/movimientos/{id}/anulacion}) contra PostgreSQL real: control de versión,
 * campos según el tipo, estado anulado, propietario y peticiones simultáneas.
 */
@SpringBootTest
class EdicionYAnulacionControllerTest extends PruebaConContenedores {

    private static final String RUTA = "/api/v1/movimientos";
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final LocalDate AYER = LocalDate.now(Movimiento.ZONA_CONTABLE).minusDays(1);
    private static final int HILOS = 6;

    @Autowired
    private WebApplicationContext contexto;

    @Autowired
    private JdbcTemplate jdbc;

    private MockMvc mvc;

    private final UUID ana = UUID.randomUUID();
    private UUID salario;
    private UUID mercado;
    private UUID aseo;

    @BeforeEach
    void preparar() {
        mvc = MockMvcBuilders.webAppContextSetup(contexto).apply(springSecurity()).build();
        salario = categoria(ana, "INGRESO", "Salario");
        mercado = categoria(ana, "GASTO", "Mercado");
        aseo = categoria(ana, "GASTO", "Aseo");
    }

    @Test
    void sin_token_responde_401() throws Exception {
        String id = UUID.randomUUID().toString();

        assertThat(estado(patch(RUTA + "/" + id).contentType(MediaType.APPLICATION_JSON)
                .content("{\"version\": 0}"))).isEqualTo(401);
        assertThat(estado(post(RUTA + "/" + id + "/anulacion").contentType(MediaType.APPLICATION_JSON)
                .content("{\"motivo\": \"Error\"}"))).isEqualTo(401);
    }

    // ---------- Editar ----------

    @Test
    void edita_un_ingreso_y_responde_200_con_la_version_nueva() throws Exception {
        String id = ingreso("50000");

        MvcResult resultado = editar(ana, id, """
                {"importe": 45000, "descripcion": "Venta corregida", "notas": "Revisado", "version": 0}
                """);

        assertThat(resultado.getResponse().getStatus()).isEqualTo(200);
        JsonNode movimiento = cuerpo(resultado);
        assertThat(texto(resultado)).contains("\"importe\":45000.00");
        assertThat(movimiento.get("descripcion").asString()).isEqualTo("Venta corregida");
        assertThat(movimiento.get("notas").asString()).isEqualTo("Revisado");
        assertThat(movimiento.get("fecha").asString()).isEqualTo(AYER.toString());
        assertThat(movimiento.get("version").asLong()).isEqualTo(1L);
        assertThat(movimiento.get("motivoAnulacion").isNull()).isTrue();
        assertThat(fila(id)).containsEntry("importe", new BigDecimal("45000.00"));
    }

    @Test
    void las_lineas_enviadas_sustituyen_a_las_anteriores_y_el_importe_es_su_suma() throws Exception {
        String id = gasto("Éxito", "50000");

        MvcResult resultado = editar(ana, id, """
                {"lineas": [{"descripcion": "Arroz", "valorTotal": 40000},
                            {"descripcion": "Jabón", "cantidad": 2, "valorTotal": 5000, "categoriaId": "%s"}],
                 "version": 0}
                """.formatted(aseo));

        assertThat(resultado.getResponse().getStatus()).isEqualTo(200);
        JsonNode lineas = cuerpo(resultado).get("lineas");
        assertThat(texto(resultado)).contains("\"importe\":45000.00");
        assertThat(lineas).hasSize(2);
        assertThat(lineas.get(0).get("categoriaId").asString()).isEqualTo(mercado.toString());
        assertThat(lineas.get(1).get("categoriaId").asString()).isEqualTo(aseo.toString());
        assertThat(jdbc.queryForObject("SELECT count(*) FROM lineas_movimiento WHERE movimiento_id = ?",
                Integer.class, UUID.fromString(id))).isEqualTo(2);
    }

    @Test
    void cambiar_el_comercio_por_uno_nuevo_lo_crea_con_la_categoria_de_la_primera_linea() throws Exception {
        String id = gasto("Éxito", "50000");

        JsonNode movimiento = cuerpo(editar(ana, id, "{\"comercio\": \"Ara\", \"version\": 0}"));

        assertThat(movimiento.get("comercio").asString()).isEqualTo("Ara");
        assertThat(movimiento.get("descripcion").asString()).isEqualTo("Ara");
        assertThat(jdbc.queryForObject("SELECT categoria_id FROM comercios WHERE usuario_ref = ? AND nombre = 'Ara'",
                UUID.class, ana)).isEqualTo(mercado);
    }

    @Test
    void una_version_desactualizada_responde_409_y_no_pisa_el_cambio_anterior() throws Exception {
        String id = ingreso("50000");
        editar(ana, id, "{\"importe\": 45000, \"version\": 0}");

        MvcResult resultado = editar(ana, id, "{\"importe\": 1000, \"version\": 0}");

        assertThat(resultado.getResponse().getStatus()).isEqualTo(409);
        assertThat(cuerpo(resultado).get("type").asString()).isEqualTo("/problemas/conflicto");
        assertThat(cuerpo(resultado).get("codigo").asString()).isEqualTo("VERSION_DESACTUALIZADA");
        assertThat(fila(id)).containsEntry("importe", new BigDecimal("45000.00"));
    }

    @Test
    void ediciones_simultaneas_con_la_misma_version_dejan_pasar_solo_una() throws Exception {
        String id = ingreso("50000");
        List<Integer> estados = Collections.synchronizedList(new ArrayList<>());

        EnParalelo.Resultado resultado = EnParalelo.ejecutar(HILOS, () -> {
            try {
                estados.add(editar(ana, id, "{\"importe\": 1000, \"version\": 0}").getResponse().getStatus());
            } catch (Exception error) {
                throw new IllegalStateException(error);
            }
        });

        assertThat(resultado.errores()).isEmpty();
        assertThat(estados).hasSize(HILOS);
        assertThat(estados.stream().filter(estado -> estado == 200).count()).isEqualTo(1);
        assertThat(estados.stream().filter(estado -> estado == 409).count()).isEqualTo(HILOS - 1);
        assertThat(fila(id)).containsEntry("version", 1L);
    }

    @Test
    void sin_version_responde_400() throws Exception {
        String id = ingreso("50000");

        MvcResult resultado = editar(ana, id, "{\"importe\": 1000}");

        assertThat(resultado.getResponse().getStatus()).isEqualTo(400);
        assertThat(erroresPorCampo(cuerpo(resultado))).containsExactly("version: La versión es obligatoria");
    }

    @Test
    void un_ingreso_no_admite_comercio_y_un_gasto_no_admite_importe() throws Exception {
        String ingreso = ingreso("50000");
        String gasto = gasto("Éxito", "50000");

        MvcResult enIngreso = editar(ana, ingreso, "{\"comercio\": \"Éxito\", \"version\": 0}");
        MvcResult enGasto = editar(ana, gasto, "{\"importe\": 100, \"version\": 0}");

        assertThat(enIngreso.getResponse().getStatus()).isEqualTo(400);
        assertThat(cuerpo(enIngreso).get("codigo").asString()).isEqualTo("CAMPOS_DE_GASTO_EN_UN_INGRESO");
        assertThat(enGasto.getResponse().getStatus()).isEqualTo(400);
        assertThat(cuerpo(enGasto).get("codigo").asString()).isEqualTo("CAMPOS_DE_INGRESO_EN_UN_GASTO");
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {
            "{\"tipo\": \"GASTO\", \"version\": 0}",
            "{\"estado\": \"ANULADO\", \"version\": 0}",
            "{\"descripcion\": \"  \", \"version\": 0}",
            "{\"importe\": -5, \"version\": 0}",
            "{\"lineas\": [], \"version\": 0}",
            "{\"version\": -1}"})
    void un_cuerpo_con_campos_no_admitidos_o_fuera_de_las_reglas_responde_400(String json) throws Exception {
        String id = ingreso("50000");

        MvcResult resultado = editar(ana, id, json);

        assertThat(resultado.getResponse().getStatus()).isEqualTo(400);
        assertThat(resultado.getResponse().getContentType()).startsWith(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        assertThat(fila(id)).containsEntry("version", 0L);
    }

    @Test
    void una_fecha_futura_responde_400_con_su_codigo() throws Exception {
        String id = ingreso("50000");

        MvcResult resultado = editar(ana, id, """
                {"fecha": "%s", "version": 0}
                """.formatted(AYER.plusDays(2)));

        assertThat(resultado.getResponse().getStatus()).isEqualTo(400);
        assertThat(cuerpo(resultado).get("codigo").asString()).isEqualTo("FECHA_FUTURA");
    }

    // ---------- Anular ----------

    @Test
    void anula_con_motivo_y_el_movimiento_sigue_consultable() throws Exception {
        String id = gasto("Éxito", "10000");

        MvcResult resultado = anular(ana, id, "{\"motivo\": \"  Lo registré dos veces \"}");

        assertThat(resultado.getResponse().getStatus()).isEqualTo(200);
        JsonNode anulado = cuerpo(resultado);
        assertThat(anulado.get("estado").asString()).isEqualTo("ANULADO");
        assertThat(anulado.get("motivoAnulacion").asString()).isEqualTo("Lo registré dos veces");
        assertThat(anulado.get("version").asLong()).isEqualTo(1L);
        assertThat(anulado.get("lineas")).hasSize(1);
        assertThat(cuerpo(mvc.perform(get(RUTA + "/" + id).with(tokenDe(ana))).andReturn())).isEqualTo(anulado);
    }

    @Test
    void no_se_anula_dos_veces_ni_se_edita_un_anulado() throws Exception {
        String id = gasto("Éxito", "10000");
        anular(ana, id, "{\"motivo\": \"Error\"}");

        MvcResult otraVez = anular(ana, id, "{\"motivo\": \"Otra vez\"}");
        MvcResult edicion = editar(ana, id, "{\"descripcion\": \"Otra\", \"version\": 1}");

        assertThat(otraVez.getResponse().getStatus()).isEqualTo(409);
        assertThat(cuerpo(otraVez).get("codigo").asString()).isEqualTo("YA_ANULADO");
        assertThat(edicion.getResponse().getStatus()).isEqualTo(409);
        assertThat(cuerpo(edicion).get("codigo").asString()).isEqualTo("MOVIMIENTO_ANULADO");
        assertThat(jdbc.queryForObject("SELECT motivo_anulacion FROM movimientos WHERE id = ?",
                String.class, UUID.fromString(id))).isEqualTo("Error");
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', textBlock = """
            {}                       | motivo: El motivo es obligatorio
            {"motivo": "   "}        | motivo: El motivo es obligatorio
            {"motivo": "LARGO"}      | motivo: El motivo admite como máximo 200 caracteres
            """)
    void un_motivo_vacio_o_largo_responde_400(String json, String error) throws Exception {
        String id = ingreso("50000");

        MvcResult resultado = anular(ana, id, json.replace("LARGO", "m".repeat(201)));

        assertThat(resultado.getResponse().getStatus()).isEqualTo(400);
        assertThat(erroresPorCampo(cuerpo(resultado))).containsExactly(error);
        assertThat(fila(id)).containsEntry("estado", "EFECTIVO");
    }

    // ---------- Propietario ----------

    @Test
    void un_movimiento_ajeno_responde_404_igual_que_uno_inexistente_y_queda_intacto() throws Exception {
        String deAna = ingreso("50000");
        UUID luis = UUID.randomUUID();
        String inexistente = UUID.randomUUID().toString();

        MvcResult editarAjeno = editar(luis, deAna, "{\"importe\": 1, \"version\": 0}");
        MvcResult editarInexistente = editar(luis, inexistente, "{\"importe\": 1, \"version\": 0}");
        MvcResult anularAjeno = anular(luis, deAna, "{\"motivo\": \"Intruso\"}");

        assertThat(editarAjeno.getResponse().getStatus()).isEqualTo(404);
        assertThat(anularAjeno.getResponse().getStatus()).isEqualTo(404);
        assertThat(sinInstancia(cuerpo(editarAjeno))).isEqualTo(sinInstancia(cuerpo(editarInexistente)));
        assertThat(sinInstancia(cuerpo(anularAjeno))).isEqualTo(sinInstancia(cuerpo(editarInexistente)));
        assertThat(fila(deAna)).containsEntry("importe", new BigDecimal("50000.00"))
                .containsEntry("estado", "EFECTIVO").containsEntry("version", 0L);
    }

    // ---------- Ayudas ----------

    private int estado(MockHttpServletRequestBuilder peticion) throws Exception {
        return mvc.perform(peticion).andReturn().getResponse().getStatus();
    }

    private MvcResult editar(UUID usuario, String id, String json) throws Exception {
        return mvc.perform(patch(RUTA + "/" + id).with(tokenDe(usuario))
                .contentType(MediaType.APPLICATION_JSON).content(json)).andReturn();
    }

    private MvcResult anular(UUID usuario, String id, String json) throws Exception {
        return mvc.perform(post(RUTA + "/" + id + "/anulacion").with(tokenDe(usuario))
                .contentType(MediaType.APPLICATION_JSON).content(json)).andReturn();
    }

    private String ingreso(String importe) throws Exception {
        return registrar("""
                {"tipo": "INGRESO", "importe": %s, "fecha": "%s", "categoriaId": "%s", "descripcion": "Venta"}
                """.formatted(importe, AYER, salario));
    }

    private String gasto(String comercio, String valor) throws Exception {
        return registrar("""
                {"tipo": "GASTO", "fecha": "%s", "comercio": "%s", "categoriaComercioId": "%s",
                 "lineas": [{"descripcion": "Arroz", "valorTotal": %s}]}
                """.formatted(AYER, comercio, mercado, valor));
    }

    private String registrar(String json) throws Exception {
        MvcResult resultado = mvc.perform(post(RUTA).with(tokenDe(ana))
                .contentType(MediaType.APPLICATION_JSON).content(json)).andReturn();
        assertThat(resultado.getResponse().getStatus()).isEqualTo(201);
        return cuerpo(resultado).get("id").asString();
    }

    private UUID categoria(UUID usuario, String tipo, String nombre) {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO categorias (id, usuario_ref, tipo, nombre) VALUES (?, ?, ?, ?)",
                id, usuario, tipo, nombre);
        return id;
    }

    private Map<String, Object> fila(String id) {
        return jdbc.queryForMap("SELECT importe, estado, version FROM movimientos WHERE id = ?", UUID.fromString(id));
    }

    private static RequestPostProcessor tokenDe(UUID usuario) {
        return jwt().jwt(token -> token.subject(usuario.toString()));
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

    private static List<String> erroresPorCampo(JsonNode error) {
        List<String> errores = new ArrayList<>();
        error.get("errores").forEach(e -> errores.add(e.get("campo").asString() + ": " + e.get("mensaje").asString()));
        return errores;
    }
}
