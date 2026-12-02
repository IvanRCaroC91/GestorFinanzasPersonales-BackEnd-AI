package com.smartkash.finanzas.cuentas.adaptadores.web;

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
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * Comprueba las rutas que listan, crean y editan cuentas: seguridad, dueño de los datos, validación de
 * la entrada, conflictos y forma del JSON.
 *
 * <p>Qué hace: arranca el servicio completo contra el PostgreSQL desechable que comparten las
 * pruebas, siembra cuentas con SQL o las crea por HTTP con MockMvc, y comprueba tanto la
 * respuesta como lo que quedó guardado en la tabla. Las peticiones pasan por la
 * cadena de filtros real ({@code springSecurity()}), así que se comprueba también qué ocurre
 * sin token.</p>
 *
 * <p>Qué es MockMvc: un cliente HTTP de pruebas que entrega la petición a Spring sin abrir un
 * puerto de red. Recorre los mismos filtros, controladores y manejadores de errores que una
 * petición real.</p>
 *
 * <p>Cómo se simula el token: {@code jwt()} de Spring Security Test entrega a los filtros un
 * token ya validado con el {@code sub} que se le indique, sin firmarlo ni descargar claves. Así
 * esta prueba se centra en la ruta; la validación real de la firma se prueba en
 * {@code ValidadorDeTokensTest} y en {@code RecorridoConTokenRealTest}.</p>
 *
 * <p>Independencia: cada prueba usa personas al azar, así que no le afectan las cuentas que
 * dejen otras pruebas en la base compartida.</p>
 *
 * <p>Necesita Docker abierto.</p>
 */
@SpringBootTest
class CuentasControllerTest extends PruebaConContenedores {

    private static final String RUTA = "/api/v1/cuentas";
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

    // ---------- Sin un token válido ----------

    /**
     * Sin token responde {@code 401} con el error estándar del servicio (RFC 9457): tipo,
     * título y explicación genérica. La cabecera {@code WWW-Authenticate} dice solo
     * {@code Bearer}, sin el motivo del rechazo, y no se crea sesión en el servidor.
     */
    @Test
    void sin_token_responde_401_con_el_error_estandar() throws Exception {
        MvcResult resultado = mvc.perform(get(RUTA)).andReturn();

        assertThat(resultado.getResponse().getStatus()).isEqualTo(401);
        assertThat(resultado.getResponse().getHeader(HttpHeaders.WWW_AUTHENTICATE)).isEqualTo("Bearer");
        assertThat(resultado.getResponse().getContentType()).startsWith(MediaType.APPLICATION_PROBLEM_JSON_VALUE);

        JsonNode error = cuerpo(resultado);
        assertThat(error.get("type").asString()).isEqualTo("/problemas/no-autenticado");
        assertThat(error.get("title").asString()).isEqualTo("Se requiere autenticación");
        assertThat(error.get("status").asInt()).isEqualTo(401);
        assertThat(error.get("detail").asString()).isEqualTo("Se requiere un token de acceso válido.");

        assertThat(resultado.getRequest().getSession(false)).isNull();
        assertThat(resultado.getResponse().getHeader(HttpHeaders.SET_COOKIE)).isNull();
    }

    /**
     * Un token ilegible recibe exactamente la misma respuesta que la falta de token: quien
     * prueba tokens no aprende nada del motivo del rechazo.
     */
    @Test
    void un_token_ilegible_recibe_la_misma_respuesta_que_la_falta_de_token() throws Exception {
        MvcResult sinToken = mvc.perform(get(RUTA)).andReturn();
        MvcResult ilegible = mvc.perform(get(RUTA)
                .header(HttpHeaders.AUTHORIZATION, "Bearer esto-no-es-un-token")).andReturn();

        assertThat(ilegible.getResponse().getStatus()).isEqualTo(401);
        assertThat(ilegible.getResponse().getHeader(HttpHeaders.WWW_AUTHENTICATE)).isEqualTo("Bearer");
        assertThat(cuerpo(ilegible)).isEqualTo(cuerpo(sinToken));
    }

    // ---------- Con token ----------

    /** Una persona sin cuentas recibe {@code 200} con una lista vacía, no un error. */
    @Test
    void sin_cuentas_devuelve_una_lista_vacia() throws Exception {
        MvcResult resultado = mvc.perform(get(RUTA).with(tokenDe(UUID.randomUUID()))).andReturn();

        assertThat(resultado.getResponse().getStatus()).isEqualTo(200);
        assertThat(cuerpo(resultado).isArray()).isTrue();
        assertThat(cuerpo(resultado).isEmpty()).isTrue();
    }

    /**
     * Devuelve solo las cuentas del dueño del token, ordenadas por nombre. Por defecto deja fuera
     * las archivadas; con {@code incluirArchivadas=true} también las muestra. Las de otra
     * persona no aparecen en ningún caso.
     */
    @Test
    void devuelve_solo_las_cuentas_del_dueno_del_token_ordenadas_por_nombre() throws Exception {
        UUID ana = UUID.randomUUID();
        UUID otra = UUID.randomUUID();
        sembrar(ana, "Nomina", false);
        sembrar(ana, "Ahorro", true);
        sembrar(otra, "Cuenta ajena", false);

        MvcResult resultado = mvc.perform(get(RUTA).with(tokenDe(ana))).andReturn();

        assertThat(resultado.getResponse().getStatus()).isEqualTo(200);
        assertThat(nombres(cuerpo(resultado))).containsExactly("Nomina");

        MvcResult conArchivadas = mvc.perform(get(RUTA).with(tokenDe(ana))
                .param("incluirArchivadas", "true")).andReturn();

        assertThat(conArchivadas.getResponse().getStatus()).isEqualTo(200);
        assertThat(nombres(cuerpo(conArchivadas))).containsExactly("Ahorro", "Nomina");
    }

    /**
     * El dueño sale siempre del token. Si la petición trae el identificador de otra persona en
     * la dirección, se ignora: nadie puede pedir las cuentas de otro cambiando la URL.
     */
    @Test
    void ignora_el_identificador_de_otra_persona_enviado_en_la_peticion() throws Exception {
        UUID ana = UUID.randomUUID();
        UUID victima = UUID.randomUUID();
        sembrar(ana, "De Ana", false);
        sembrar(victima, "De la victima", false);

        MvcResult resultado = mvc.perform(get(RUTA).with(tokenDe(ana))
                .param("usuario", victima.toString())
                .param("usuarioRef", victima.toString())
                .param("sub", victima.toString())).andReturn();

        assertThat(resultado.getResponse().getStatus()).isEqualTo(200);
        assertThat(nombres(cuerpo(resultado))).containsExactly("De Ana");
    }

    /**
     * El JSON de cada cuenta tiene exactamente los campos del contrato, con su formato: el
     * saldo como número con sus céntimos y su signo, la fecha como {@code AAAA-MM-DD} y el tipo
     * con su nombre, y la versión que hay que devolver al editar. No incluye el dueño.
     */
    @Test
    void cada_cuenta_tiene_exactamente_los_campos_del_contrato() throws Exception {
        UUID ana = UUID.randomUUID();
        UUID id = UUID.randomUUID();
        jdbc.update(
                """
                INSERT INTO cuentas (id, usuario_ref, tipo, nombre, saldo_inicial, fecha_inicio,
                                     predeterminada, archivada)
                VALUES (?, ?, 'BILLETERA', 'Monedero digital', -1250.50, ?, true, false)
                """,
                id, ana, LocalDate.of(2025, 12, 31));

        MvcResult resultado = mvc.perform(get(RUTA).with(tokenDe(ana))).andReturn();

        assertThat(resultado.getResponse().getContentType()).startsWith(MediaType.APPLICATION_JSON_VALUE);
        JsonNode cuenta = cuerpo(resultado).get(0);
        assertThat(nombresDeCampos(cuenta)).containsExactlyInAnyOrder(
                "id", "tipo", "nombre", "saldoInicial", "fechaInicio", "predeterminada", "archivada", "version");
        assertThat(cuenta.get("id").asString()).isEqualTo(id.toString());
        assertThat(cuenta.get("tipo").asString()).isEqualTo("BILLETERA");
        assertThat(cuenta.get("nombre").asString()).isEqualTo("Monedero digital");
        assertThat(cuenta.get("saldoInicial").isNumber()).isTrue();
        assertThat(cuenta.get("saldoInicial").decimalValue()).isEqualByComparingTo(new BigDecimal("-1250.50"));
        assertThat(cuenta.get("fechaInicio").asString()).isEqualTo("2025-12-31");
        assertThat(cuenta.get("predeterminada").asBoolean()).isTrue();
        assertThat(cuenta.get("archivada").asBoolean()).isFalse();
        assertThat(cuenta.get("version").asLong()).isZero();
    }

    // ---------- Crear una cuenta ----------

    /**
     * Crear una cuenta responde {@code 201} con la cuenta creada: los ocho campos del contrato,
     * el saldo con sus dos decimales aunque se enviara sin ellos y una cabecera
     * {@code Location} relativa que apunta a la cuenta. Después, la cuenta aparece al listar.
     *
     * <p>Por qué se mira el texto del JSON y no solo el número: {@code 1000000} y
     * {@code 1000000.00} valen lo mismo, pero el contrato promete los céntimos; solo el texto
     * muestra si están.</p>
     */
    @Test
    void crea_la_cuenta_y_responde_201_con_su_ubicacion() throws Exception {
        UUID ana = UUID.randomUUID();

        MvcResult resultado = crear(ana, """
                {"tipo": "AHORROS", "nombre": "Ahorros Banco X", "saldoInicial": 1000000,
                 "fechaInicio": "2026-11-01"}
                """);

        assertThat(resultado.getResponse().getStatus()).isEqualTo(201);
        assertThat(resultado.getResponse().getContentType()).startsWith(MediaType.APPLICATION_JSON_VALUE);
        JsonNode cuenta = cuerpo(resultado);
        assertThat(nombresDeCampos(cuenta)).containsExactlyInAnyOrder(
                "id", "tipo", "nombre", "saldoInicial", "fechaInicio", "predeterminada", "archivada", "version");
        String id = cuenta.get("id").asString();
        assertThat(UUID.fromString(id)).isNotNull();
        assertThat(cuenta.get("tipo").asString()).isEqualTo("AHORROS");
        assertThat(cuenta.get("nombre").asString()).isEqualTo("Ahorros Banco X");
        assertThat(resultado.getResponse().getContentAsString(StandardCharsets.UTF_8))
                .contains("\"saldoInicial\":1000000.00");
        assertThat(cuenta.get("fechaInicio").asString()).isEqualTo("2026-11-01");
        assertThat(cuenta.get("predeterminada").asBoolean()).isFalse();
        assertThat(cuenta.get("archivada").asBoolean()).isFalse();
        assertThat(cuenta.get("version").asLong()).isZero();
        assertThat(resultado.getResponse().getHeader(HttpHeaders.LOCATION)).isEqualTo(RUTA + "/" + id);

        JsonNode lista = cuerpo(mvc.perform(get(RUTA).with(tokenDe(ana))).andReturn());
        assertThat(ids(lista)).containsExactly(id);
        assertThat(lista.get(0).get("nombre").asString()).isEqualTo("Ahorros Banco X");
    }

    /** Crear sin token responde el mismo {@code 401} que listar, y no se crea nada. */
    @Test
    void crear_sin_token_responde_401_sin_crear_nada() throws Exception {
        String nombre = "Sin token " + UUID.randomUUID().toString().substring(0, 8);

        MvcResult resultado = mvc.perform(post(RUTA)
                .contentType(MediaType.APPLICATION_JSON)
                .content(cuerpoValido(nombre))).andReturn();

        assertThat(resultado.getResponse().getStatus()).isEqualTo(401);
        assertThat(resultado.getResponse().getHeader(HttpHeaders.WWW_AUTHENTICATE)).isEqualTo("Bearer");
        assertThat(cuerpo(resultado).get("type").asString()).isEqualTo("/problemas/no-autenticado");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM cuentas WHERE nombre = ?", Integer.class, nombre))
                .isZero();
    }

    /**
     * Si faltan los datos obligatorios, la respuesta es un único {@code 400} con un error por
     * campo, ordenados por nombre de campo: la pantalla los muestra todos a la vez y la misma
     * petición recibe siempre la misma respuesta.
     */
    @Test
    void sin_datos_obligatorios_responde_400_con_un_error_por_campo() throws Exception {
        UUID ana = UUID.randomUUID();

        MvcResult resultado = crear(ana, "{\"nombre\": \"\"}");

        assertThat(resultado.getResponse().getStatus()).isEqualTo(400);
        assertThat(resultado.getResponse().getContentType()).startsWith(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        JsonNode error = cuerpo(resultado);
        assertThat(error.get("type").asString()).isEqualTo("/problemas/validacion");
        assertThat(error.get("title").asString()).isEqualTo("Datos de entrada inválidos");
        assertThat(error.get("detail").asString()).isEqualTo("Revisa los campos indicados.");
        assertThat(erroresPorCampo(error)).containsExactly(
                "fechaInicio: La fecha de inicio es obligatoria",
                "nombre: El nombre es obligatorio",
                "saldoInicial: El saldo inicial es obligatorio",
                "tipo: El tipo de cuenta es obligatorio");
        assertThat(cuentasDe(ana)).isZero();
    }

    /**
     * Un dato con buena forma JSON pero fuera de las reglas responde {@code 400} con el error de
     * ese campo. El mensaje dice qué se esperaba, pero nunca repite el valor enviado.
     *
     * <p>Qué es {@code @CsvSource}: da a la prueba una fila de datos por ejecución; aquí cada
     * columna va separada por {@code |}.</p>
     *
     * @param campo   campo que se estropea
     * @param valor   valor JSON que se envía en ese campo
     * @param mensaje mensaje esperado para ese campo
     */
    @ParameterizedTest(name = "{0} = {1}")
    @CsvSource(delimiter = '|', textBlock = """
            saldoInicial | 1.505         | El saldo inicial admite como máximo 12 dígitos enteros y 2 decimales
            saldoInicial | 1000000000000 | El saldo inicial admite como máximo 12 dígitos enteros y 2 decimales
            nombre       | LARGO_61      | El nombre admite como máximo 60 caracteres
            """)
    void un_dato_fuera_de_las_reglas_responde_400_sin_repetir_el_valor(
            String campo, String valor, String mensaje) throws Exception {
        UUID ana = UUID.randomUUID();
        String enviado = "LARGO_61".equals(valor) ? "\"" + "n".repeat(61) + "\"" : valor;
        String json = cuerpoValido("Ahorros")
                .replaceFirst("\"" + campo + "\": [^,}]+", "\"" + campo + "\": " + enviado);
        assertThat(json).contains(enviado);

        MvcResult resultado = crear(ana, json);

        assertThat(resultado.getResponse().getStatus()).isEqualTo(400);
        assertThat(erroresPorCampo(cuerpo(resultado))).containsExactly(campo + ": " + mensaje);
        assertThat(resultado.getResponse().getContentAsString(StandardCharsets.UTF_8))
                .doesNotContain(enviado.replace("\"", ""));
        assertThat(cuentasDe(ana)).isZero();
    }

    /**
     * Un cuerpo que no se puede convertir en la solicitud responde {@code 400} y no crea nada:
     * JSON mal escrito, un tipo de cuenta que no existe o un campo que la solicitud no tiene.
     *
     * @param json el cuerpo enviado
     */
    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {
            "{\"tipo\": \"AHORROS\", \"nombre\": ",
            "{\"tipo\": \"XYZ\", \"nombre\": \"Ahorros\", \"saldoInicial\": 0, \"fechaInicio\": \"2026-01-01\"}",
            "{\"tipo\": \"AHORROS\", \"nombre\": \"Ahorros\", \"saldoInicial\": 0, \"fechaInicio\": \"2026-01-01\", \"color\": \"rojo\"}"})
    void un_cuerpo_ilegible_responde_400_sin_crear_nada(String json) throws Exception {
        UUID ana = UUID.randomUUID();

        MvcResult resultado = crear(ana, json);

        assertThat(resultado.getResponse().getStatus()).isEqualTo(400);
        assertThat(resultado.getResponse().getContentType()).startsWith(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        assertThat(cuerpo(resultado).get("type").asString()).isEqualTo("/problemas/validacion");
        assertThat(cuentasDe(ana)).isZero();
    }

    /**
     * El dueño no se puede fijar desde el cuerpo: una solicitud que trae {@code usuarioId}
     * responde {@code 400} y no crea ninguna cuenta, ni a nombre de quien llama ni a nombre de
     * la persona indicada.
     */
    @Test
    void rechaza_el_dueno_enviado_en_el_cuerpo_sin_crear_nada() throws Exception {
        UUID ana = UUID.randomUUID();
        UUID victima = UUID.randomUUID();
        String json = cuerpoValido("Robada").replace("{", "{\"usuarioId\": \"" + victima + "\", ");

        MvcResult resultado = crear(ana, json);

        assertThat(resultado.getResponse().getStatus()).isEqualTo(400);
        assertThat(cuerpo(resultado).get("detail").asString())
                .isEqualTo("La solicitud contiene un campo que no está permitido.");
        assertThat(cuentasDe(ana)).isZero();
        assertThat(cuentasDe(victima)).isZero();
    }

    /**
     * Repetir un nombre que la persona ya usa, aunque cambien las mayúsculas, responde
     * {@code 409} con el código {@code NOMBRE_REPETIDO} y no crea la segunda cuenta.
     */
    @Test
    void un_nombre_repetido_responde_409() throws Exception {
        UUID ana = UUID.randomUUID();
        assertThat(crear(ana, cuerpoValido("Ahorros")).getResponse().getStatus()).isEqualTo(201);

        MvcResult resultado = crear(ana, cuerpoValido("AHORROS"));

        assertThat(resultado.getResponse().getStatus()).isEqualTo(409);
        assertThat(resultado.getResponse().getContentType()).startsWith(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        JsonNode error = cuerpo(resultado);
        assertThat(error.get("type").asString()).isEqualTo("/problemas/conflicto");
        assertThat(error.get("title").asString()).isEqualTo("Conflicto con el estado actual");
        assertThat(error.get("status").asInt()).isEqualTo(409);
        assertThat(error.get("detail").asString()).isEqualTo("Ya tienes una cuenta con ese nombre.");
        assertThat(error.get("codigo").asString()).isEqualTo("NOMBRE_REPETIDO");
        assertThat(cuentasDe(ana)).isEqualTo(1);
    }

    /**
     * Pedir una segunda cuenta predeterminada responde {@code 409} con el código
     * {@code PREDETERMINADA_EXISTENTE}: la primera sigue siendo la predeterminada y la segunda
     * no se crea.
     */
    @Test
    void una_segunda_predeterminada_responde_409() throws Exception {
        UUID ana = UUID.randomUUID();
        assertThat(crear(ana, cuerpoPredeterminado("Nomina")).getResponse().getStatus()).isEqualTo(201);

        MvcResult resultado = crear(ana, cuerpoPredeterminado("Ahorros"));

        assertThat(resultado.getResponse().getStatus()).isEqualTo(409);
        JsonNode error = cuerpo(resultado);
        assertThat(error.get("detail").asString()).isEqualTo("Ya tienes una cuenta predeterminada.");
        assertThat(error.get("codigo").asString()).isEqualTo("PREDETERMINADA_EXISTENTE");
        assertThat(jdbc.queryForList(
                "SELECT nombre FROM cuentas WHERE usuario_ref = ? AND predeterminada", String.class, ana))
                .containsExactly("Nomina");
        assertThat(cuentasDe(ana)).isEqualTo(1);
    }

    /** El nombre es único por persona: dos personas crean el mismo y cada una ve solo la suya. */
    @Test
    void dos_personas_pueden_crear_el_mismo_nombre_y_cada_una_ve_la_suya() throws Exception {
        UUID ana = UUID.randomUUID();
        UUID luis = UUID.randomUUID();

        MvcResult deAna = crear(ana, cuerpoValido("Ahorros"));
        MvcResult deLuis = crear(luis, cuerpoValido("Ahorros"));

        assertThat(deAna.getResponse().getStatus()).isEqualTo(201);
        assertThat(deLuis.getResponse().getStatus()).isEqualTo(201);
        String idDeAna = cuerpo(deAna).get("id").asString();
        String idDeLuis = cuerpo(deLuis).get("id").asString();
        assertThat(idDeAna).isNotEqualTo(idDeLuis);
        assertThat(ids(cuerpo(mvc.perform(get(RUTA).with(tokenDe(ana))).andReturn()))).containsExactly(idDeAna);
        assertThat(ids(cuerpo(mvc.perform(get(RUTA).with(tokenDe(luis))).andReturn()))).containsExactly(idDeLuis);
    }

    /**
     * Lo que queda en la tabla: la fila es del {@code sub} del token, el nombre está guardado
     * sin los espacios sobrantes, el saldo con dos decimales y, si no se envió
     * {@code predeterminada}, queda en {@code false}.
     */
    @Test
    void guarda_la_cuenta_a_nombre_del_token_con_el_nombre_limpio_y_sin_predeterminar() throws Exception {
        UUID ana = UUID.randomUUID();

        MvcResult resultado = crear(ana, cuerpoValido("   Cartera  "));

        assertThat(resultado.getResponse().getStatus()).isEqualTo(201);
        Map<String, Object> fila = jdbc.queryForMap(
                "SELECT usuario_ref, nombre, saldo_inicial, predeterminada, archivada FROM cuentas WHERE id = ?",
                UUID.fromString(cuerpo(resultado).get("id").asString()));
        assertThat(fila.get("usuario_ref")).isEqualTo(ana);
        assertThat(fila.get("nombre")).isEqualTo("Cartera");
        assertThat(fila.get("saldo_inicial")).isEqualTo(new BigDecimal("-25.50"));
        assertThat(fila.get("predeterminada")).isEqualTo(false);
        assertThat(fila.get("archivada")).isEqualTo(false);
    }

    // ---------- Editar una cuenta ----------

    /**
     * Renombrar responde {@code 200} con la cuenta completa, el nombre nuevo sin espacios
     * sobrantes y la versión subida en uno. La tabla queda igual que la respuesta.
     */
    @Test
    void renombra_y_responde_200_con_la_version_subida() throws Exception {
        UUID ana = UUID.randomUUID();
        String id = idDe(crear(ana, cuerpoValido("Ahorros")));

        MvcResult resultado = editar(ana, id, "{\"nombre\": \"  Ahorros Banco X \", \"version\": 0}");

        assertThat(resultado.getResponse().getStatus()).isEqualTo(200);
        assertThat(resultado.getResponse().getContentType()).startsWith(MediaType.APPLICATION_JSON_VALUE);
        JsonNode cuenta = cuerpo(resultado);
        assertThat(nombresDeCampos(cuenta)).containsExactlyInAnyOrder(
                "id", "tipo", "nombre", "saldoInicial", "fechaInicio", "predeterminada", "archivada", "version");
        assertThat(cuenta.get("id").asString()).isEqualTo(id);
        assertThat(cuenta.get("nombre").asString()).isEqualTo("Ahorros Banco X");
        assertThat(cuenta.get("version").asLong()).isEqualTo(1);
        assertThat(cuenta.get("archivada").asBoolean()).isFalse();
        assertThat(fila(id)).containsEntry("nombre", "Ahorros Banco X").containsEntry("version", 1L);
    }

    /**
     * Archivar y después reactivar: cada paso responde {@code 200}, cambia la marca y sube la
     * versión. El segundo paso usa la versión que devolvió el primero, como haría la pantalla.
     */
    @Test
    void archiva_y_despues_reactiva() throws Exception {
        UUID ana = UUID.randomUUID();
        String id = idDe(crear(ana, cuerpoValido("Ahorros")));

        MvcResult archivada = editar(ana, id, "{\"archivada\": true, \"version\": 0}");

        assertThat(archivada.getResponse().getStatus()).isEqualTo(200);
        assertThat(cuerpo(archivada).get("archivada").asBoolean()).isTrue();
        assertThat(cuerpo(archivada).get("version").asLong()).isEqualTo(1);
        assertThat(fila(id)).containsEntry("archivada", true);

        MvcResult reactivada = editar(ana, id, "{\"archivada\": false, \"version\": 1}");

        assertThat(reactivada.getResponse().getStatus()).isEqualTo(200);
        assertThat(cuerpo(reactivada).get("archivada").asBoolean()).isFalse();
        assertThat(cuerpo(reactivada).get("version").asLong()).isEqualTo(2);
        assertThat(fila(id)).containsEntry("archivada", false);
    }

    /**
     * Una cuenta archivada por la ruta deja de salir en el listado por defecto y vuelve a
     * aparecer, marcada como archivada, al pedirlo con {@code incluirArchivadas=true}.
     */
    @Test
    void la_archivada_sale_del_listado_por_defecto_y_aparece_con_el_filtro() throws Exception {
        UUID ana = UUID.randomUUID();
        String ahorros = idDe(crear(ana, cuerpoValido("Ahorros")));
        String cartera = idDe(crear(ana, cuerpoValido("Cartera")));
        assertThat(editar(ana, ahorros, "{\"archivada\": true, \"version\": 0}").getResponse().getStatus())
                .isEqualTo(200);

        JsonNode porDefecto = cuerpo(mvc.perform(get(RUTA).with(tokenDe(ana))).andReturn());
        JsonNode explicitoFalso = cuerpo(mvc.perform(get(RUTA).with(tokenDe(ana))
                .param("incluirArchivadas", "false")).andReturn());
        JsonNode conArchivadas = cuerpo(mvc.perform(get(RUTA).with(tokenDe(ana))
                .param("incluirArchivadas", "true")).andReturn());

        assertThat(ids(porDefecto)).containsExactly(cartera);
        assertThat(ids(explicitoFalso)).containsExactly(cartera);
        assertThat(ids(conArchivadas)).containsExactly(ahorros, cartera);
        assertThat(conArchivadas.get(0).get("archivada").asBoolean()).isTrue();
    }

    /**
     * Regla de seguridad: editar la cuenta de otra persona responde exactamente lo mismo que
     * editar una que no existe, un {@code 404} con el error estándar que no menciona el
     * identificador (salvo en {@code instance}, que solo repite la ruta pedida).
     * Así nadie puede averiguar qué identificadores existen. La cuenta ajena queda intacta.
     */
    @Test
    void una_cuenta_ajena_y_una_inexistente_dan_el_mismo_404() throws Exception {
        UUID ana = UUID.randomUUID();
        UUID luis = UUID.randomUUID();
        String deLuis = idDe(crear(luis, cuerpoValido("Ahorros")));
        String inexistente = UUID.randomUUID().toString();

        MvcResult ajena = editar(ana, deLuis, "{\"nombre\": \"Robada\", \"archivada\": true, \"version\": 0}");
        MvcResult noExiste = editar(ana, inexistente, "{\"nombre\": \"Robada\", \"archivada\": true, \"version\": 0}");

        assertThat(ajena.getResponse().getStatus()).isEqualTo(404);
        assertThat(ajena.getResponse().getContentType()).startsWith(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        JsonNode error = cuerpo(ajena);
        assertThat(error.get("type").asString()).isEqualTo("/problemas/no-encontrado");
        assertThat(error.get("title").asString()).isEqualTo("Recurso no encontrado");
        assertThat(error.get("status").asInt()).isEqualTo(404);
        assertThat(error.get("detail").asString()).isEqualTo("No encontramos esa cuenta.");
        // "instance" repite la ruta que la propia persona pidió; el resto del error no debe
        // contener el identificador.
        assertThat(sinInstancia(error).toString()).doesNotContain(deLuis);

        assertThat(noExiste.getResponse().getStatus()).isEqualTo(404);
        assertThat(sinInstancia(cuerpo(noExiste))).isEqualTo(sinInstancia(error));
        assertThat(fila(deLuis)).containsEntry("nombre", "Ahorros").containsEntry("archivada", false)
                .containsEntry("version", 0L).containsEntry("usuario_ref", luis);
    }

    /**
     * Si otra pestaña ya cambió la cuenta, la versión enviada está desactualizada: responde
     * {@code 409} con el código {@code VERSION_DESACTUALIZADA} y no pisa el cambio anterior.
     */
    @Test
    void una_version_desactualizada_responde_409() throws Exception {
        UUID ana = UUID.randomUUID();
        String id = idDe(crear(ana, cuerpoValido("Ahorros")));
        assertThat(editar(ana, id, "{\"nombre\": \"Primera\", \"version\": 0}").getResponse().getStatus())
                .isEqualTo(200);

        MvcResult resultado = editar(ana, id, "{\"nombre\": \"Segunda\", \"version\": 0}");

        assertThat(resultado.getResponse().getStatus()).isEqualTo(409);
        assertThat(resultado.getResponse().getContentType()).startsWith(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        JsonNode error = cuerpo(resultado);
        assertThat(error.get("type").asString()).isEqualTo("/problemas/conflicto");
        assertThat(error.get("codigo").asString()).isEqualTo("VERSION_DESACTUALIZADA");
        assertThat(error.get("detail").asString())
                .isEqualTo("La cuenta cambió mientras la editabas. Vuelve a cargarla e inténtalo de nuevo.");
        assertThat(fila(id)).containsEntry("nombre", "Primera").containsEntry("version", 1L);
    }

    /**
     * Renombrar con el nombre de otra cuenta propia, aunque cambien las mayúsculas, responde
     * {@code 409} con {@code NOMBRE_REPETIDO}, el mismo código que al crear.
     */
    @Test
    void renombrar_con_un_nombre_repetido_responde_409() throws Exception {
        UUID ana = UUID.randomUUID();
        crear(ana, cuerpoValido("Cartera"));
        String id = idDe(crear(ana, cuerpoValido("Ahorros")));

        MvcResult resultado = editar(ana, id, "{\"nombre\": \"CARTERA\", \"version\": 0}");

        assertThat(resultado.getResponse().getStatus()).isEqualTo(409);
        assertThat(cuerpo(resultado).get("codigo").asString()).isEqualTo("NOMBRE_REPETIDO");
        assertThat(fila(id)).containsEntry("nombre", "Ahorros").containsEntry("version", 0L);
    }

    /**
     * Enviar el propio nombre no es un conflicto. Si es idéntico no hay nada que cambiar y la
     * versión no sube; si solo cambian las mayúsculas, es un cambio real y se guarda.
     */
    @Test
    void renombrar_con_el_propio_nombre_no_es_conflicto() throws Exception {
        UUID ana = UUID.randomUUID();
        String id = idDe(crear(ana, cuerpoValido("Ahorros")));

        MvcResult igual = editar(ana, id, "{\"nombre\": \"Ahorros\", \"version\": 0}");

        assertThat(igual.getResponse().getStatus()).isEqualTo(200);
        assertThat(cuerpo(igual).get("version").asLong()).isZero();

        MvcResult mayusculas = editar(ana, id, "{\"nombre\": \"AHORROS\", \"version\": 0}");

        assertThat(mayusculas.getResponse().getStatus()).isEqualTo(200);
        assertThat(cuerpo(mayusculas).get("nombre").asString()).isEqualTo("AHORROS");
        assertThat(cuerpo(mayusculas).get("version").asLong()).isEqualTo(1);
    }

    /**
     * Un cuerpo que incumple las reglas responde {@code 400} con el error estándar y no cambia
     * nada en la tabla: falta la versión, la versión es negativa, el nombre está vacío o en
     * blanco, el nombre tiene 61 caracteres o no se pide ningún cambio.
     *
     * @param caso  descripción del caso
     * @param json  el cuerpo enviado
     * @param error el error por campo esperado, como "campo: mensaje"
     */
    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', textBlock = """
            sin version         | {"nombre": "Nuevo"}                 | version: La versión es obligatoria
            version negativa    | {"nombre": "Nuevo", "version": -1}  | version: La versión no puede ser negativa
            nombre vacio        | {"nombre": "", "version": 0}        | nombre: El nombre no puede estar vacío
            nombre en blanco    | {"nombre": "   ", "version": 0}     | nombre: El nombre no puede estar vacío
            nombre de 61        | {"nombre": "LARGO_61", "version": 0} | nombre: El nombre admite como máximo 60 caracteres
            sin ningun cambio   | {"version": 0}                      | conCambios: Indica al menos un cambio: nombre o archivada
            """)
    void un_cuerpo_invalido_al_editar_responde_400_sin_cambiar_nada(
            String caso, String json, String error) throws Exception {
        UUID ana = UUID.randomUUID();
        String id = idDe(crear(ana, cuerpoValido("Ahorros")));

        MvcResult resultado = editar(ana, id, json.replace("LARGO_61", "n".repeat(61)));

        assertThat(resultado.getResponse().getStatus()).isEqualTo(400);
        assertThat(resultado.getResponse().getContentType()).startsWith(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        assertThat(cuerpo(resultado).get("type").asString()).isEqualTo("/problemas/validacion");
        assertThat(erroresPorCampo(cuerpo(resultado))).containsExactly(error);
        assertThat(fila(id)).containsEntry("nombre", "Ahorros").containsEntry("version", 0L);
    }

    /**
     * Campos que el cambio no admite responden {@code 400} por campo desconocido y no cambian
     * nada: {@code predeterminada} (cambiar la cuenta predeterminada queda fuera de esta ruta),
     * {@code usuarioId} (el dueño sale siempre del token, así que nadie puede regalar ni
     * apropiarse una cuenta) y cualquier otro, como el tipo.
     *
     * @param campo el campo de más, ya escrito como JSON
     */
    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"\"predeterminada\": true", "\"usuarioId\": \"USUARIO\"", "\"tipo\": \"AHORROS\""})
    void un_campo_no_admitido_al_editar_responde_400_sin_cambiar_nada(String campo) throws Exception {
        UUID ana = UUID.randomUUID();
        UUID victima = UUID.randomUUID();
        String id = idDe(crear(ana, cuerpoValido("Ahorros")));
        String json = "{\"nombre\": \"Nuevo\", \"version\": 0, " + campo.replace("USUARIO", victima.toString()) + "}";

        MvcResult resultado = editar(ana, id, json);

        assertThat(resultado.getResponse().getStatus()).isEqualTo(400);
        assertThat(cuerpo(resultado).get("detail").asString())
                .isEqualTo("La solicitud contiene un campo que no está permitido.");
        assertThat(fila(id)).containsEntry("nombre", "Ahorros").containsEntry("version", 0L)
                .containsEntry("predeterminada", false).containsEntry("usuario_ref", ana);
        assertThat(cuentasDe(victima)).isZero();
    }

    /** Un identificador de cuenta que no es un UUID responde {@code 400}, no {@code 404} ni {@code 500}. */
    @Test
    void un_identificador_que_no_es_uuid_responde_400() throws Exception {
        MvcResult resultado = editar(UUID.randomUUID(), "no-es-un-uuid", "{\"nombre\": \"Nuevo\", \"version\": 0}");

        assertThat(resultado.getResponse().getStatus()).isEqualTo(400);
        assertThat(resultado.getResponse().getContentType()).startsWith(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
    }

    /** Un valor de {@code incluirArchivadas} que no es un booleano responde {@code 400}. */
    @Test
    void un_filtro_de_archivadas_que_no_es_booleano_responde_400() throws Exception {
        MvcResult resultado = mvc.perform(get(RUTA).with(tokenDe(UUID.randomUUID()))
                .param("incluirArchivadas", "quizas")).andReturn();

        assertThat(resultado.getResponse().getStatus()).isEqualTo(400);
        assertThat(resultado.getResponse().getContentType()).startsWith(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
    }

    /** Editar sin token responde el {@code 401} estándar y no cambia nada. */
    @Test
    void editar_sin_token_responde_401_sin_cambiar_nada() throws Exception {
        UUID ana = UUID.randomUUID();
        String id = idDe(crear(ana, cuerpoValido("Ahorros")));

        MvcResult resultado = mvc.perform(patch(RUTA + "/" + id)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"nombre\": \"Nuevo\", \"version\": 0}")).andReturn();

        assertThat(resultado.getResponse().getStatus()).isEqualTo(401);
        assertThat(resultado.getResponse().getHeader(HttpHeaders.WWW_AUTHENTICATE)).isEqualTo("Bearer");
        assertThat(cuerpo(resultado).get("type").asString()).isEqualTo("/problemas/no-autenticado");
        assertThat(fila(id)).containsEntry("nombre", "Ahorros").containsEntry("version", 0L);
    }

    /**
     * Dos personas con una cuenta del mismo nombre no se afectan: si una la renombra y la
     * archiva, la de la otra sigue igual, con su nombre, su versión y visible en su listado.
     */
    @Test
    void editar_la_cuenta_de_una_persona_no_afecta_a_la_de_otra() throws Exception {
        UUID ana = UUID.randomUUID();
        UUID luis = UUID.randomUUID();
        String deAna = idDe(crear(ana, cuerpoValido("Ahorros")));
        String deLuis = idDe(crear(luis, cuerpoValido("Ahorros")));

        MvcResult resultado = editar(ana, deAna, "{\"nombre\": \"Viejos\", \"archivada\": true, \"version\": 0}");

        assertThat(resultado.getResponse().getStatus()).isEqualTo(200);
        assertThat(fila(deLuis)).containsEntry("nombre", "Ahorros").containsEntry("archivada", false)
                .containsEntry("version", 0L);
        assertThat(ids(cuerpo(mvc.perform(get(RUTA).with(tokenDe(luis))).andReturn()))).containsExactly(deLuis);
        assertThat(ids(cuerpo(mvc.perform(get(RUTA).with(tokenDe(ana))).andReturn()))).isEmpty();
    }

    // ---------- Ayudas ----------

    /* Envía la petición de cambio con el token de la persona indicada. */
    private MvcResult editar(UUID usuario, String id, String json) throws Exception {
        return mvc.perform(patch(RUTA + "/" + id).with(tokenDe(usuario))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json)).andReturn();
    }

    /* Identificador de la cuenta devuelta en una respuesta. */
    private static String idDe(MvcResult resultado) throws Exception {
        return cuerpo(resultado).get("id").asString();
    }

    /* La fila guardada de una cuenta, con las columnas que interesan a las pruebas de edición. */
    private Map<String, Object> fila(String id) {
        return jdbc.queryForMap(
                "SELECT usuario_ref, nombre, predeterminada, archivada, version FROM cuentas WHERE id = ?",
                UUID.fromString(id));
    }

    /*
     * El error sin el campo "instance", que lleva la dirección pedida y por tanto cambia de una
     * petición a otra. Todo lo demás debe ser idéntico.
     */
    private static JsonNode sinInstancia(JsonNode error) {
        tools.jackson.databind.node.ObjectNode copia = (tools.jackson.databind.node.ObjectNode) error.deepCopy();
        copia.remove("instance");
        return copia;
    }

    /* Envía la petición de alta con el token de la persona indicada. */
    private MvcResult crear(UUID usuario, String json) throws Exception {
        return mvc.perform(post(RUTA).with(tokenDe(usuario))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json)).andReturn();
    }

    /* Un cuerpo correcto, sin predeterminada; cada prueba cambia solo lo que quiere estropear. */
    private static String cuerpoValido(String nombre) {
        return "{\"tipo\": \"EFECTIVO\", \"nombre\": \"%s\", \"saldoInicial\": -25.5, \"fechaInicio\": \"2026-01-01\"}"
                .formatted(nombre);
    }

    private static String cuerpoPredeterminado(String nombre) {
        return cuerpoValido(nombre).replace("}", ", \"predeterminada\": true}");
    }

    private int cuentasDe(UUID usuario) {
        return jdbc.queryForObject("SELECT count(*) FROM cuentas WHERE usuario_ref = ?", Integer.class, usuario);
    }

    /* Cada error por campo como "campo: mensaje", en el orden en que llegó. */
    private static List<String> erroresPorCampo(JsonNode error) {
        List<String> errores = new ArrayList<>();
        error.get("errores").forEach(e -> errores.add(e.get("campo").asString() + ": " + e.get("mensaje").asString()));
        return errores;
    }

    private static List<String> ids(JsonNode cuentas) {
        List<String> ids = new ArrayList<>();
        cuentas.forEach(cuenta -> ids.add(cuenta.get("id").asString()));
        return ids;
    }

    /* Simula un token ya validado cuyo dato sub es la persona indicada. */
    private static org.springframework.test.web.servlet.request.RequestPostProcessor tokenDe(UUID usuario) {
        return jwt().jwt(token -> token.subject(usuario.toString()));
    }

    private void sembrar(UUID usuario, String nombre, boolean archivada) {
        jdbc.update(
                """
                INSERT INTO cuentas (id, usuario_ref, tipo, nombre, saldo_inicial, fecha_inicio, archivada)
                VALUES (?, ?, 'AHORROS', ?, 0, ?, ?)
                """,
                UUID.randomUUID(), usuario, nombre, LocalDate.of(2026, 1, 1), archivada);
    }

    private static JsonNode cuerpo(MvcResult resultado) throws Exception {
        return JSON.readTree(resultado.getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    private static List<String> nombres(JsonNode cuentas) {
        List<String> nombres = new ArrayList<>();
        cuentas.forEach(cuenta -> nombres.add(cuenta.get("nombre").asString()));
        return nombres;
    }

    private static List<String> nombresDeCampos(JsonNode nodo) {
        List<String> campos = new ArrayList<>();
        nodo.propertyNames().forEach(campos::add);
        return campos;
    }
}
