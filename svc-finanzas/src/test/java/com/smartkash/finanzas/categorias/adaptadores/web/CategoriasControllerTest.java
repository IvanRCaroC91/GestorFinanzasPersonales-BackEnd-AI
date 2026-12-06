package com.smartkash.finanzas.categorias.adaptadores.web;

import com.smartkash.finanzas.PruebaConContenedores;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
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

import java.nio.charset.StandardCharsets;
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
 * Pruebas HTTP de {@code /api/v1/categorias} contra PostgreSQL real: siembra inicial, filtro por
 * tipo, alta, renombrado, conflictos, validación y aislamiento entre personas.
 */
@SpringBootTest
class CategoriasControllerTest extends PruebaConContenedores {

    private static final String RUTA = "/api/v1/categorias";
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private static final List<String> INGRESOS_POR_DEFECTO = List.of("Inversiones", "Otros Ingresos", "Salario");
    private static final List<String> GASTOS_POR_DEFECTO = List.of("Aseo", "Cafetería", "Educación", "Mascotas",
            "Mercado", "Ropa", "Seguros", "Servicios", "Tecnología", "Transporte");

    @Autowired
    private WebApplicationContext contexto;

    @Autowired
    private JdbcTemplate jdbc;

    private MockMvc mvc;

    @BeforeEach
    void preparar() {
        mvc = MockMvcBuilders.webAppContextSetup(contexto).apply(springSecurity()).build();
    }

    @Test
    void sin_token_responde_401() throws Exception {
        MvcResult resultado = mvc.perform(get(RUTA)).andReturn();

        assertThat(resultado.getResponse().getStatus()).isEqualTo(401);
        assertThat(cuerpo(resultado).get("type").asString()).isEqualTo("/problemas/no-autenticado");
    }

    // ---------- Consultar ----------

    @Test
    void la_primera_consulta_siembra_las_categorias_por_defecto_ordenadas_por_tipo_y_nombre() throws Exception {
        UUID ana = UUID.randomUUID();

        MvcResult resultado = listar(ana, null);

        assertThat(resultado.getResponse().getStatus()).isEqualTo(200);
        JsonNode lista = cuerpo(resultado);
        List<String> esperados = new ArrayList<>(INGRESOS_POR_DEFECTO);
        esperados.addAll(GASTOS_POR_DEFECTO);
        assertThat(nombres(lista)).containsExactlyElementsOf(esperados);
        assertThat(campos(lista.get(0))).containsExactlyInAnyOrder("id", "tipo", "nombre", "color", "icono", "version");
        assertThat(lista.get(0).get("tipo").asString()).isEqualTo("INGRESO");
        assertThat(lista.get(3).get("tipo").asString()).isEqualTo("GASTO");
        lista.forEach(categoria -> {
            assertThat(categoria.get("color").asString()).matches("#[0-9A-F]{6}");
            assertThat(categoria.get("icono").asString()).isNotBlank();
        });
    }

    @Test
    void las_categorias_por_defecto_traen_su_color_y_su_icono() throws Exception {
        UUID ana = UUID.randomUUID();

        JsonNode mascotas = buscarPorNombre(cuerpo(listar(ana, "GASTO")), "Mascotas");

        assertThat(mascotas.get("color").asString()).isEqualTo("#FDD835");
        assertThat(mascotas.get("icono").asString()).isEqualTo("dog");
    }

    @Test
    void consultar_varias_veces_no_vuelve_a_sembrar() throws Exception {
        UUID ana = UUID.randomUUID();

        listar(ana, null);
        listar(ana, null);

        assertThat(categoriasDe(ana)).isEqualTo(INGRESOS_POR_DEFECTO.size() + GASTOS_POR_DEFECTO.size());
    }

    @Test
    void filtra_por_tipo() throws Exception {
        UUID ana = UUID.randomUUID();

        assertThat(nombres(cuerpo(listar(ana, "GASTO")))).containsExactlyElementsOf(GASTOS_POR_DEFECTO);
        assertThat(nombres(cuerpo(listar(ana, "INGRESO")))).containsExactlyElementsOf(INGRESOS_POR_DEFECTO);
    }

    @Test
    void un_tipo_desconocido_en_el_filtro_responde_400() throws Exception {
        MvcResult resultado = listar(UUID.randomUUID(), "AHORRO");

        assertThat(resultado.getResponse().getStatus()).isEqualTo(400);
        assertThat(resultado.getResponse().getContentType()).startsWith(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
    }

    @Test
    void cada_persona_ve_solo_sus_categorias() throws Exception {
        UUID ana = UUID.randomUUID();
        UUID luis = UUID.randomUUID();
        idDe(crear(luis, "{\"tipo\": \"GASTO\", \"nombre\": \"Gimnasio\"}"));

        assertThat(nombres(cuerpo(listar(ana, "GASTO")))).doesNotContain("Gimnasio");
        assertThat(nombres(cuerpo(listar(luis, "GASTO")))).contains("Gimnasio");
    }

    // ---------- Crear ----------

    @Test
    void crea_y_responde_201_con_su_ubicacion() throws Exception {
        UUID ana = UUID.randomUUID();

        MvcResult resultado = crear(ana, "{\"tipo\": \"GASTO\", \"nombre\": \"  Gimnasio \"}");

        assertThat(resultado.getResponse().getStatus()).isEqualTo(201);
        JsonNode categoria = cuerpo(resultado);
        assertThat(campos(categoria)).containsExactlyInAnyOrder("id", "tipo", "nombre", "color", "icono", "version");
        String id = categoria.get("id").asString();
        assertThat(resultado.getResponse().getHeader(HttpHeaders.LOCATION)).isEqualTo(RUTA + "/" + id);
        assertThat(categoria.get("nombre").asString()).isEqualTo("Gimnasio");
        assertThat(categoria.get("version").asLong()).isZero();
        assertThat(fila(id)).containsEntry("usuario_ref", ana).containsEntry("tipo", "GASTO");
        assertThat(categoria.get("color").isNull()).isTrue();
        assertThat(categoria.get("icono").isNull()).isTrue();
    }

    @Test
    void crea_con_color_e_icono() throws Exception {
        UUID ana = UUID.randomUUID();

        MvcResult resultado = crear(ana,
                "{\"tipo\": \"GASTO\", \"nombre\": \"Gimnasio\", \"color\": \"#1e88e5\", \"icono\": \"dumbbell\"}");

        assertThat(resultado.getResponse().getStatus()).isEqualTo(201);
        assertThat(cuerpo(resultado).get("color").asString()).isEqualTo("#1e88e5");
        assertThat(cuerpo(resultado).get("icono").asString()).isEqualTo("dumbbell");
        assertThat(fila(idDe(resultado))).containsEntry("color", "#1e88e5").containsEntry("icono", "dumbbell");
    }

    @Test
    void un_nombre_repetido_en_el_mismo_tipo_responde_409_y_en_otro_tipo_se_permite() throws Exception {
        UUID ana = UUID.randomUUID();
        assertThat(crear(ana, "{\"tipo\": \"GASTO\", \"nombre\": \"Viajes\"}").getResponse().getStatus())
                .isEqualTo(201);

        MvcResult repetido = crear(ana, "{\"tipo\": \"GASTO\", \"nombre\": \"VIAJES\"}");
        MvcResult otroTipo = crear(ana, "{\"tipo\": \"INGRESO\", \"nombre\": \"Viajes\"}");

        assertThat(repetido.getResponse().getStatus()).isEqualTo(409);
        assertThat(cuerpo(repetido).get("codigo").asString()).isEqualTo("NOMBRE_REPETIDO");
        assertThat(cuerpo(repetido).get("detail").asString()).isEqualTo("Ya tienes una categoría con ese nombre.");
        assertThat(otroTipo.getResponse().getStatus()).isEqualTo(201);
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', textBlock = """
            sin tipo        | {"nombre": "Viajes"}                   | tipo: El tipo es obligatorio
            nombre vacio    | {"tipo": "GASTO", "nombre": ""}        | nombre: El nombre es obligatorio
            nombre de 51    | {"tipo": "GASTO", "nombre": "LARGO"}   | nombre: El nombre admite como máximo 50 caracteres
            color sin almohadilla | {"tipo": "GASTO", "nombre": "Viajes", "color": "FDD835"} | color: El color debe tener el formato #RRGGBB
            color con nombre      | {"tipo": "GASTO", "nombre": "Viajes", "color": "rojo"}   | color: El color debe tener el formato #RRGGBB
            icono con espacios    | {"tipo": "GASTO", "nombre": "Viajes", "icono": "un perro"} | icono: El ícono debe tener entre 1 y 30 letras, números, guiones o guiones bajos
            icono vacio           | {"tipo": "GASTO", "nombre": "Viajes", "icono": ""}       | icono: El ícono debe tener entre 1 y 30 letras, números, guiones o guiones bajos
            """)
    void un_dato_invalido_al_crear_responde_400(String caso, String json, String error) throws Exception {
        UUID ana = UUID.randomUUID();

        MvcResult resultado = crear(ana, json.replace("LARGO", "n".repeat(51)));

        assertThat(resultado.getResponse().getStatus()).isEqualTo(400);
        assertThat(erroresPorCampo(cuerpo(resultado))).containsExactly(error);
        assertThat(categoriasDe(ana)).isZero();
    }

    @Test
    void el_dueno_enviado_en_el_cuerpo_se_rechaza() throws Exception {
        UUID ana = UUID.randomUUID();
        UUID victima = UUID.randomUUID();

        MvcResult resultado = crear(ana,
                "{\"tipo\": \"GASTO\", \"nombre\": \"Viajes\", \"usuarioId\": \"" + victima + "\"}");

        assertThat(resultado.getResponse().getStatus()).isEqualTo(400);
        assertThat(categoriasDe(ana)).isZero();
        assertThat(categoriasDe(victima)).isZero();
    }

    // ---------- Renombrar ----------

    @Test
    void renombra_y_sube_la_version() throws Exception {
        UUID ana = UUID.randomUUID();
        String id = idDe(crear(ana, "{\"tipo\": \"GASTO\", \"nombre\": \"Viajes\"}"));

        MvcResult resultado = renombrar(ana, id, "{\"nombre\": \"Vacaciones\", \"version\": 0}");

        assertThat(resultado.getResponse().getStatus()).isEqualTo(200);
        assertThat(cuerpo(resultado).get("nombre").asString()).isEqualTo("Vacaciones");
        assertThat(cuerpo(resultado).get("version").asLong()).isEqualTo(1);
        assertThat(fila(id)).containsEntry("nombre", "Vacaciones").containsEntry("version", 1L);
    }

    @Test
    void una_version_desactualizada_responde_409() throws Exception {
        UUID ana = UUID.randomUUID();
        String id = idDe(crear(ana, "{\"tipo\": \"GASTO\", \"nombre\": \"Viajes\"}"));
        renombrar(ana, id, "{\"nombre\": \"Primera\", \"version\": 0}");

        MvcResult resultado = renombrar(ana, id, "{\"nombre\": \"Segunda\", \"version\": 0}");

        assertThat(resultado.getResponse().getStatus()).isEqualTo(409);
        assertThat(cuerpo(resultado).get("codigo").asString()).isEqualTo("VERSION_DESACTUALIZADA");
        assertThat(fila(id)).containsEntry("nombre", "Primera");
    }

    @Test
    void renombrar_con_un_nombre_ya_usado_responde_409() throws Exception {
        UUID ana = UUID.randomUUID();
        crear(ana, "{\"tipo\": \"GASTO\", \"nombre\": \"Viajes\"}");
        String id = idDe(crear(ana, "{\"tipo\": \"GASTO\", \"nombre\": \"Ocio\"}"));

        MvcResult resultado = renombrar(ana, id, "{\"nombre\": \"viajes\", \"version\": 0}");

        assertThat(resultado.getResponse().getStatus()).isEqualTo(409);
        assertThat(cuerpo(resultado).get("codigo").asString()).isEqualTo("NOMBRE_REPETIDO");
        assertThat(fila(id)).containsEntry("nombre", "Ocio");
    }

    @Test
    void una_categoria_ajena_y_una_inexistente_dan_el_mismo_404() throws Exception {
        UUID ana = UUID.randomUUID();
        UUID luis = UUID.randomUUID();
        String deLuis = idDe(crear(luis, "{\"tipo\": \"GASTO\", \"nombre\": \"Viajes\"}"));

        MvcResult ajena = renombrar(ana, deLuis, "{\"nombre\": \"Robada\", \"version\": 0}");
        MvcResult inexistente = renombrar(ana, UUID.randomUUID().toString(), "{\"nombre\": \"Robada\", \"version\": 0}");

        assertThat(ajena.getResponse().getStatus()).isEqualTo(404);
        assertThat(cuerpo(ajena).get("detail").asString()).isEqualTo("No encontramos esa categoría.");
        assertThat(sinInstancia(cuerpo(ajena)).toString()).doesNotContain(deLuis);
        assertThat(sinInstancia(cuerpo(inexistente))).isEqualTo(sinInstancia(cuerpo(ajena)));
        assertThat(fila(deLuis)).containsEntry("nombre", "Viajes").containsEntry("usuario_ref", luis);
    }

    @Test
    void renombrar_sin_version_responde_400() throws Exception {
        UUID ana = UUID.randomUUID();
        String id = idDe(crear(ana, "{\"tipo\": \"GASTO\", \"nombre\": \"Viajes\"}"));

        MvcResult resultado = renombrar(ana, id, "{\"nombre\": \"Ocio\"}");

        assertThat(resultado.getResponse().getStatus()).isEqualTo(400);
        assertThat(erroresPorCampo(cuerpo(resultado))).containsExactly("version: La versión es obligatoria");
    }

    // ---------- Color e ícono ----------

    @Test
    void cambia_solo_el_color_y_sube_la_version() throws Exception {
        UUID ana = UUID.randomUUID();
        String id = idDe(crear(ana, "{\"tipo\": \"GASTO\", \"nombre\": \"Viajes\", \"icono\": \"plane\"}"));

        MvcResult resultado = renombrar(ana, id, "{\"color\": \"#00ACC1\", \"version\": 0}");

        assertThat(resultado.getResponse().getStatus()).isEqualTo(200);
        JsonNode categoria = cuerpo(resultado);
        assertThat(categoria.get("nombre").asString()).isEqualTo("Viajes");
        assertThat(categoria.get("color").asString()).isEqualTo("#00ACC1");
        assertThat(categoria.get("icono").asString()).isEqualTo("plane");
        assertThat(categoria.get("version").asLong()).isEqualTo(1);
        assertThat(fila(id)).containsEntry("color", "#00ACC1").containsEntry("version", 1L);
    }

    @Test
    void cambia_nombre_color_e_icono_en_una_sola_peticion() throws Exception {
        UUID ana = UUID.randomUUID();
        String id = idDe(crear(ana, "{\"tipo\": \"GASTO\", \"nombre\": \"Viajes\"}"));

        MvcResult resultado = renombrar(ana, id,
                "{\"nombre\": \"Vacaciones\", \"color\": \"#000000\", \"icono\": \"palm-tree\", \"version\": 0}");

        assertThat(resultado.getResponse().getStatus()).isEqualTo(200);
        assertThat(fila(id)).containsEntry("nombre", "Vacaciones").containsEntry("color", "#000000")
                .containsEntry("icono", "palm-tree").containsEntry("version", 1L);
    }

    @Test
    void un_cambio_sin_nombre_color_ni_icono_responde_400() throws Exception {
        UUID ana = UUID.randomUUID();
        String id = idDe(crear(ana, "{\"tipo\": \"GASTO\", \"nombre\": \"Viajes\"}"));

        MvcResult resultado = renombrar(ana, id, "{\"version\": 0}");

        assertThat(resultado.getResponse().getStatus()).isEqualTo(400);
        assertThat(erroresPorCampo(cuerpo(resultado)))
                .containsExactly("conCambios: Indica al menos un cambio: nombre, color o icono");
        assertThat(fila(id)).containsEntry("version", 0L);
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', textBlock = """
            color invalido | {"color": "#12345", "version": 0}   | color: El color debe tener el formato #RRGGBB
            icono invalido | {"icono": "<b>", "version": 0}      | icono: El ícono debe tener entre 1 y 30 letras, números, guiones o guiones bajos
            nombre vacio   | {"nombre": "  ", "version": 0}      | nombre: El nombre no puede estar vacío
            tipo           | {"tipo": "INGRESO", "version": 0}   | -
            """)
    void un_cambio_invalido_responde_400_sin_cambiar_nada(String caso, String json, String error) throws Exception {
        UUID ana = UUID.randomUUID();
        String id = idDe(crear(ana, "{\"tipo\": \"GASTO\", \"nombre\": \"Viajes\"}"));

        MvcResult resultado = renombrar(ana, id, json);

        assertThat(resultado.getResponse().getStatus()).isEqualTo(400);
        if (!"-".equals(error)) {
            assertThat(erroresPorCampo(cuerpo(resultado))).containsExactly(error);
        }
        assertThat(fila(id)).containsEntry("nombre", "Viajes").containsEntry("tipo", "GASTO")
                .containsEntry("version", 0L);
    }

    // ---------- Ayudas ----------

    private static JsonNode buscarPorNombre(JsonNode lista, String nombre) {
        for (JsonNode nodo : lista) {
            if (nombre.equals(nodo.get("nombre").asString())) {
                return nodo;
            }
        }
        throw new AssertionError("No aparece la categoría " + nombre);
    }

    private MvcResult listar(UUID usuario, String tipo) throws Exception {
        var peticion = get(RUTA).with(tokenDe(usuario));
        if (tipo != null) {
            peticion.param("tipo", tipo);
        }
        return mvc.perform(peticion).andReturn();
    }

    private MvcResult crear(UUID usuario, String json) throws Exception {
        return mvc.perform(post(RUTA).with(tokenDe(usuario))
                .contentType(MediaType.APPLICATION_JSON).content(json)).andReturn();
    }

    private MvcResult renombrar(UUID usuario, String id, String json) throws Exception {
        return mvc.perform(patch(RUTA + "/" + id).with(tokenDe(usuario))
                .contentType(MediaType.APPLICATION_JSON).content(json)).andReturn();
    }

    private Map<String, Object> fila(String id) {
        return jdbc.queryForMap("SELECT usuario_ref, tipo, nombre, color, icono, version FROM categorias WHERE id = ?",
                UUID.fromString(id));
    }

    private int categoriasDe(UUID usuario) {
        return jdbc.queryForObject("SELECT count(*) FROM categorias WHERE usuario_ref = ?", Integer.class, usuario);
    }

    private static RequestPostProcessor tokenDe(UUID usuario) {
        return jwt().jwt(token -> token.subject(usuario.toString()));
    }

    private static String idDe(MvcResult resultado) throws Exception {
        return cuerpo(resultado).get("id").asString();
    }

    private static JsonNode cuerpo(MvcResult resultado) throws Exception {
        return JSON.readTree(resultado.getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    private static JsonNode sinInstancia(JsonNode error) {
        ObjectNode copia = (ObjectNode) error.deepCopy();
        copia.remove("instance");
        return copia;
    }

    private static List<String> nombres(JsonNode lista) {
        List<String> nombres = new ArrayList<>();
        lista.forEach(nodo -> nombres.add(nodo.get("nombre").asString()));
        return nombres;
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
