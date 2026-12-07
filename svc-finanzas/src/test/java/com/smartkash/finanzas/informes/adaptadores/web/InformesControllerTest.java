package com.smartkash.finanzas.informes.adaptadores.web;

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
import tools.jackson.databind.node.ObjectNode;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * Pruebas HTTP de las consultas del mes contra PostgreSQL real: ejecución de los presupuestos,
 * distribución del gasto por categoría y detalle de los productos de una categoría. Todas se
 * calculan desde las líneas de los gastos efectivos del mes.
 */
@SpringBootTest
class InformesControllerTest extends PruebaConContenedores {

    private static final String EJECUCION = "/api/v1/presupuestos/ejecucion";
    private static final String DISTRIBUCION = "/api/v1/dashboard/distribucion";
    private static final String DETALLE = "/api/v1/dashboard/categorias/%s/detalle";
    /** Lee los decimales tal como llegan, sin pasar por double ni quitar ceros finales. */
    private static final JsonMapper JSON = JsonMapper.builder()
            .enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS)
            .disable(JsonNodeFeature.STRIP_TRAILING_BIGDECIMAL_ZEROES)
            .build();

    /** Mes anterior al actual en Bogotá: todas sus fechas son pasadas y válidas. */
    private static final YearMonth MES = YearMonth.now(ZoneId.of("America/Bogota")).minusMonths(1);

    @Autowired
    private WebApplicationContext contexto;

    @Autowired
    private JdbcTemplate jdbc;

    private MockMvc mvc;

    private final UUID ana = UUID.randomUUID();
    private UUID mercado;
    private UUID aseo;
    private UUID ropa;
    private UUID transporte;
    private UUID salario;
    private String compraExito;
    private String compraD1;

    /**
     * Escenario común de Ana en {@link #MES}:
     * <ul>
     *   <li>Presupuestos: Mercado 800.000 y Aseo 100.000. Ropa y Transporte no tienen.</li>
     *   <li>Éxito, día 5: Arroz 600.000 (Mercado), Jabón 50.000 (Aseo), Camisa 30.000 (Ropa).</li>
     *   <li>D1, día 8: Leche 40.000 (Mercado).</li>
     *   <li>No cuentan: un gasto anulado, un gasto del mes anterior, un ingreso y los gastos de Luis.</li>
     * </ul>
     */
    @BeforeEach
    void preparar() throws Exception {
        mvc = MockMvcBuilders.webAppContextSetup(contexto).apply(springSecurity()).build();

        mercado = categoria(ana, "GASTO", "Mercado", "#43A047", "shopping-cart");
        aseo = categoria(ana, "GASTO", "Aseo", "#00ACC1", "spray-can");
        ropa = categoria(ana, "GASTO", "Ropa", null, null);
        transporte = categoria(ana, "GASTO", "Transporte", "#F4511E", "bus");
        salario = categoria(ana, "INGRESO", "Salario", "#2E7D32", "briefcase");
        presupuesto(ana, mercado, MES, "800000");
        presupuesto(ana, aseo, MES, "100000");
        presupuesto(ana, transporte, MES.minusMonths(1), "50000");

        compraExito = registrar(ana, gasto("Éxito", mercado, MES.atDay(5),
                linea("Arroz", "600000", null), linea("Jabón", "50000", aseo), linea("Camisa", "30000", ropa)));
        compraD1 = registrar(ana, gasto("D1", mercado, MES.atDay(8), linea("Leche", "40000", null)));

        String anulado = registrar(ana, gasto("Éxito", null, MES.atDay(9), linea("Televisor", "999999", null)));
        jdbc.update("UPDATE movimientos SET estado = 'ANULADO', motivo_anulacion = 'Prueba' WHERE id = ?",
                UUID.fromString(anulado));
        registrar(ana, gasto("Éxito", null, MES.minusMonths(1).atEndOfMonth(), linea("Arroz", "500000", null)));
        registrar(ana, """
                {"tipo": "INGRESO", "importe": 4500000, "fecha": "%s", "categoriaId": "%s", "descripcion": "Sueldo"}
                """.formatted(MES.atDay(1), salario));

        UUID luis = UUID.randomUUID();
        UUID mercadoDeLuis = categoria(luis, "GASTO", "Mercado", null, null);
        presupuesto(luis, mercadoDeLuis, MES, "10");
        registrar(luis, gasto("Éxito", mercadoDeLuis, MES.atDay(5), linea("Arroz", "777777", null)));
    }

    // ---------- Seguridad y parámetros ----------

    @Test
    void sin_token_responde_401() throws Exception {
        assertThat(estado(get(EJECUCION).param("mes", MES.toString()))).isEqualTo(401);
        assertThat(estado(get(DISTRIBUCION).param("mes", MES.toString()))).isEqualTo(401);
        assertThat(estado(get(DETALLE.formatted(mercado)).param("mes", MES.toString()))).isEqualTo(401);
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {EJECUCION, DISTRIBUCION, "/api/v1/dashboard/categorias/ID/detalle"})
    void sin_mes_o_con_un_mes_mal_escrito_responde_400(String ruta) throws Exception {
        String url = ruta.replace("ID", mercado.toString());

        MvcResult sinMes = mvc.perform(get(url).with(tokenDe(ana))).andReturn();
        MvcResult malEscrito = mvc.perform(get(url).with(tokenDe(ana)).param("mes", "2026-13")).andReturn();

        assertThat(sinMes.getResponse().getStatus()).isEqualTo(400);
        assertThat(sinMes.getResponse().getContentType()).startsWith(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        assertThat(malEscrito.getResponse().getStatus()).isEqualTo(400);
    }

    // ---------- Ejecución de los presupuestos ----------

    @Test
    void la_ejecucion_se_calcula_desde_las_lineas_y_separa_el_gasto_no_presupuestado() throws Exception {
        MvcResult resultado = consultar(EJECUCION, ana, MES);

        assertThat(resultado.getResponse().getStatus()).isEqualTo(200);
        JsonNode ejecucion = cuerpo(resultado);
        assertThat(campos(ejecucion)).containsExactlyInAnyOrder(
                "mes", "totalPlanificado", "totalEjecutadoPresupuestado", "gastoNoPresupuestado", "categorias");
        assertThat(ejecucion.get("mes").asString()).isEqualTo(MES.toString());
        assertThat(decimal(ejecucion, "totalPlanificado")).isEqualTo("900000.00");
        assertThat(decimal(ejecucion, "totalEjecutadoPresupuestado")).isEqualTo("690000.00");
        assertThat(decimal(ejecucion, "gastoNoPresupuestado")).isEqualTo("30000.00");

        JsonNode categorias = ejecucion.get("categorias");
        assertThat(categorias).hasSize(2);
        JsonNode deMercado = categorias.get(0);
        assertThat(campos(deMercado)).containsExactlyInAnyOrder(
                "categoriaId", "nombre", "limite", "ejecutado", "disponible", "porcentaje", "estado");
        assertThat(deMercado.get("categoriaId").asString()).isEqualTo(mercado.toString());
        assertThat(deMercado.get("nombre").asString()).isEqualTo("Mercado");
        assertThat(decimal(deMercado, "limite")).isEqualTo("800000.00");
        assertThat(decimal(deMercado, "ejecutado")).isEqualTo("640000.00");
        assertThat(decimal(deMercado, "disponible")).isEqualTo("160000.00");
        assertThat(decimal(deMercado, "porcentaje")).isEqualTo("80.00");
        assertThat(deMercado.get("estado").asString()).isEqualTo("CERCA");

        JsonNode deAseo = categorias.get(1);
        assertThat(deAseo.get("categoriaId").asString()).isEqualTo(aseo.toString());
        assertThat(decimal(deAseo, "ejecutado")).isEqualTo("50000.00");
        assertThat(decimal(deAseo, "porcentaje")).isEqualTo("50.00");
        assertThat(deAseo.get("estado").asString()).isEqualTo("OK");
    }

    @Test
    void un_mes_sin_presupuestos_ni_gastos_da_ceros() throws Exception {
        JsonNode ejecucion = cuerpo(consultar(EJECUCION, ana, MES.minusMonths(6)));

        assertThat(decimal(ejecucion, "totalPlanificado")).isEqualTo("0.00");
        assertThat(decimal(ejecucion, "totalEjecutadoPresupuestado")).isEqualTo("0.00");
        assertThat(decimal(ejecucion, "gastoNoPresupuestado")).isEqualTo("0.00");
        assertThat(ejecucion.get("categorias").isEmpty()).isTrue();
    }

    @Test
    void un_presupuesto_sin_gastos_aparece_al_cero_por_ciento() throws Exception {
        JsonNode ejecucion = cuerpo(consultar(EJECUCION, ana, MES.minusMonths(1)));

        JsonNode deTransporte = ejecucion.get("categorias").get(0);
        assertThat(deTransporte.get("categoriaId").asString()).isEqualTo(transporte.toString());
        assertThat(decimal(deTransporte, "ejecutado")).isEqualTo("0.00");
        assertThat(decimal(deTransporte, "porcentaje")).isEqualTo("0.00");
        assertThat(deTransporte.get("estado").asString()).isEqualTo("OK");
        assertThat(decimal(ejecucion, "gastoNoPresupuestado")).isEqualTo("500000.00");
    }

    // ---------- Edición y anulación ----------

    @Test
    void anular_un_gasto_lo_saca_de_la_ejecucion_la_distribucion_y_el_detalle() throws Exception {
        MvcResult anulacion = mvc.perform(post("/api/v1/movimientos/" + compraD1 + "/anulacion").with(tokenDe(ana))
                .contentType(MediaType.APPLICATION_JSON).content("{\"motivo\": \"Duplicado\"}")).andReturn();
        assertThat(anulacion.getResponse().getStatus()).isEqualTo(200);

        JsonNode deMercado = cuerpo(consultar(EJECUCION, ana, MES)).get("categorias").get(0);
        assertThat(deMercado.get("categoriaId").asString()).isEqualTo(mercado.toString());
        assertThat(decimal(deMercado, "ejecutado")).isEqualTo("600000.00");
        assertThat(decimal(deMercado, "porcentaje")).isEqualTo("75.00");
        assertThat(deMercado.get("estado").asString()).isEqualTo("OK");

        JsonNode enDistribucion = cuerpo(consultar(DISTRIBUCION, ana, MES)).get(0);
        assertThat(decimal(enDistribucion, "total")).isEqualTo("600000.00");
        assertThat(enDistribucion.get("numeroMovimientos").asInt()).isEqualTo(1);

        JsonNode detalle = cuerpo(consultar(DETALLE.formatted(mercado), ana, MES));
        assertThat(ids(detalle.get("lineas"), "movimientoId")).containsExactly(compraExito);
    }

    @Test
    void editar_una_linea_cambia_los_totales_del_mes() throws Exception {
        MvcResult edicion = mvc.perform(patch("/api/v1/movimientos/" + compraD1).with(tokenDe(ana))
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"lineas": [{"descripcion": "Leche", "valorTotal": 35000}], "version": 0}
                        """)).andReturn();
        assertThat(edicion.getResponse().getStatus()).isEqualTo(200);

        JsonNode ejecucion = cuerpo(consultar(EJECUCION, ana, MES));
        assertThat(decimal(ejecucion.get("categorias").get(0), "ejecutado")).isEqualTo("635000.00");
        assertThat(decimal(ejecucion, "totalEjecutadoPresupuestado")).isEqualTo("685000.00");
    }

    // ---------- Distribución ----------

    @Test
    void la_distribucion_reparte_el_gasto_por_la_categoria_de_cada_linea() throws Exception {
        MvcResult resultado = consultar(DISTRIBUCION, ana, MES);

        assertThat(resultado.getResponse().getStatus()).isEqualTo(200);
        JsonNode partes = cuerpo(resultado);
        assertThat(ids(partes, "categoriaId")).containsExactly(mercado.toString(), aseo.toString(), ropa.toString());

        JsonNode deMercado = partes.get(0);
        assertThat(campos(deMercado)).containsExactlyInAnyOrder("categoriaId", "nombre", "color", "icono", "total",
                "participacion", "numeroMovimientos", "limite", "porcentajeUsado");
        assertThat(deMercado.get("nombre").asString()).isEqualTo("Mercado");
        assertThat(deMercado.get("color").asString()).isEqualTo("#43A047");
        assertThat(deMercado.get("icono").asString()).isEqualTo("shopping-cart");
        assertThat(decimal(deMercado, "total")).isEqualTo("640000.00");
        assertThat(deMercado.get("numeroMovimientos").asInt()).isEqualTo(2);
        assertThat(decimal(deMercado, "limite")).isEqualTo("800000.00");
        assertThat(decimal(deMercado, "porcentajeUsado")).isEqualTo("80.00");

        JsonNode deRopa = partes.get(2);
        assertThat(deRopa.get("color").isNull()).isTrue();
        assertThat(deRopa.get("numeroMovimientos").asInt()).isEqualTo(1);
        assertThat(deRopa.get("limite").isNull()).isTrue();
        assertThat(deRopa.get("porcentajeUsado").isNull()).isTrue();

        assertThat(List.of(decimal(partes.get(0), "participacion"), decimal(partes.get(1), "participacion"),
                decimal(partes.get(2), "participacion"))).containsExactly("88.89", "6.94", "4.17");
    }

    @Test
    void con_incluir_vacias_aparecen_las_categorias_de_gasto_sin_gasto_pero_nunca_las_de_ingreso() throws Exception {
        JsonNode partes = cuerpo(mvc.perform(get(DISTRIBUCION).with(tokenDe(ana))
                .param("mes", MES.toString()).param("incluirVacias", "true")).andReturn());

        assertThat(ids(partes, "categoriaId")).containsExactly(
                mercado.toString(), aseo.toString(), ropa.toString(), transporte.toString());
        JsonNode deTransporte = partes.get(3);
        assertThat(decimal(deTransporte, "total")).isEqualTo("0.00");
        assertThat(decimal(deTransporte, "participacion")).isEqualTo("0.00");
        assertThat(deTransporte.get("numeroMovimientos").asInt()).isZero();
    }

    @Test
    void un_mes_sin_gastos_da_una_distribucion_vacia() throws Exception {
        assertThat(cuerpo(consultar(DISTRIBUCION, ana, MES.minusMonths(6))).isEmpty()).isTrue();
    }

    // ---------- Detalle de una categoría ----------

    @Test
    void el_detalle_lista_los_productos_de_la_categoria_con_su_comercio_del_mas_reciente_al_mas_antiguo()
            throws Exception {
        MvcResult resultado = consultar(DETALLE.formatted(mercado), ana, MES);

        assertThat(resultado.getResponse().getStatus()).isEqualTo(200);
        JsonNode detalle = cuerpo(resultado);
        assertThat(campos(detalle)).containsExactlyInAnyOrder("categoriaId", "mes", "total", "lineas");
        assertThat(detalle.get("categoriaId").asString()).isEqualTo(mercado.toString());
        assertThat(detalle.get("mes").asString()).isEqualTo(MES.toString());
        assertThat(decimal(detalle, "total")).isEqualTo("640000.00");

        JsonNode lineas = detalle.get("lineas");
        assertThat(ids(lineas, "movimientoId")).containsExactly(compraD1, compraExito);
        JsonNode leche = lineas.get(0);
        assertThat(campos(leche)).containsExactlyInAnyOrder(
                "movimientoId", "fecha", "comercio", "descripcion", "cantidad", "valorTotal");
        assertThat(leche.get("fecha").asString()).isEqualTo(MES.atDay(8).toString());
        assertThat(leche.get("comercio").asString()).isEqualTo("D1");
        assertThat(leche.get("descripcion").asString()).isEqualTo("Leche");
        assertThat(decimal(leche, "cantidad")).isEqualTo("1.000");
        assertThat(decimal(leche, "valorTotal")).isEqualTo("40000.00");
        assertThat(lineas.get(1).get("descripcion").asString()).isEqualTo("Arroz");
    }

    @Test
    void una_categoria_sin_gastos_en_el_mes_da_un_detalle_vacio() throws Exception {
        JsonNode detalle = cuerpo(consultar(DETALLE.formatted(transporte), ana, MES));

        assertThat(decimal(detalle, "total")).isEqualTo("0.00");
        assertThat(detalle.get("lineas").isEmpty()).isTrue();
    }

    @Test
    void una_categoria_ajena_responde_404_igual_que_una_inexistente() throws Exception {
        UUID deLuis = categoria(UUID.randomUUID(), "GASTO", "Mercado", null, null);

        MvcResult ajena = consultar(DETALLE.formatted(deLuis), ana, MES);
        MvcResult inexistente = consultar(DETALLE.formatted(UUID.randomUUID()), ana, MES);

        assertThat(ajena.getResponse().getStatus()).isEqualTo(404);
        assertThat(cuerpo(ajena).get("detail").asString()).isEqualTo("No encontramos esa categoría.");
        assertThat(sinInstancia(cuerpo(inexistente))).isEqualTo(sinInstancia(cuerpo(ajena)));
    }

    // ---------- Ayudas ----------

    private int estado(MockHttpServletRequestBuilder peticion) throws Exception {
        return mvc.perform(peticion).andReturn().getResponse().getStatus();
    }

    private MvcResult consultar(String ruta, UUID usuario, YearMonth mes) throws Exception {
        return mvc.perform(get(ruta).with(tokenDe(usuario)).param("mes", mes.toString())).andReturn();
    }

    private String registrar(UUID usuario, String json) throws Exception {
        MvcResult resultado = mvc.perform(post("/api/v1/movimientos").with(tokenDe(usuario))
                .contentType(MediaType.APPLICATION_JSON).content(json)).andReturn();
        assertThat(resultado.getResponse().getStatus()).isEqualTo(201);
        return cuerpo(resultado).get("id").asString();
    }

    private static String gasto(String comercio, UUID categoriaComercio, LocalDate fecha, String... lineas) {
        String categoria = categoriaComercio == null ? "" : ", \"categoriaComercioId\": \"" + categoriaComercio + "\"";
        return """
                {"tipo": "GASTO", "fecha": "%s", "comercio": "%s"%s, "lineas": [%s]}
                """.formatted(fecha, comercio, categoria, String.join(", ", lineas));
    }

    private static String linea(String descripcion, String valorTotal, UUID categoria) {
        String deCategoria = categoria == null ? "" : ", \"categoriaId\": \"" + categoria + "\"";
        return "{\"descripcion\": \"%s\", \"valorTotal\": %s%s}".formatted(descripcion, valorTotal, deCategoria);
    }

    private UUID categoria(UUID usuario, String tipo, String nombre, String color, String icono) {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO categorias (id, usuario_ref, tipo, nombre, color, icono) VALUES (?, ?, ?, ?, ?, ?)",
                id, usuario, tipo, nombre, color, icono);
        return id;
    }

    private void presupuesto(UUID usuario, UUID categoria, YearMonth mes, String limite) {
        jdbc.update("INSERT INTO presupuestos (id, usuario_ref, categoria_id, mes, limite) VALUES (?, ?, ?, ?, ?)",
                UUID.randomUUID(), usuario, categoria, mes.atDay(1), new BigDecimal(limite));
    }

    private static RequestPostProcessor tokenDe(UUID usuario) {
        return jwt().jwt(token -> token.subject(usuario.toString()));
    }

    private static JsonNode cuerpo(MvcResult resultado) throws Exception {
        return JSON.readTree(resultado.getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    /** Valor decimal del campo escrito tal como llega, para comprobar también sus decimales. */
    private static String decimal(JsonNode nodo, String campo) {
        assertThat(nodo.get(campo).isNumber()).as(campo + " es un número").isTrue();
        return nodo.get(campo).decimalValue().toPlainString();
    }

    private static JsonNode sinInstancia(JsonNode error) {
        ObjectNode copia = (ObjectNode) error.deepCopy();
        copia.remove("instance");
        return copia;
    }

    private static List<String> ids(JsonNode lista, String campo) {
        List<String> ids = new ArrayList<>();
        lista.forEach(nodo -> ids.add(nodo.get(campo).asString()));
        return ids;
    }

    private static List<String> campos(JsonNode nodo) {
        List<String> campos = new ArrayList<>();
        nodo.propertyNames().forEach(campos::add);
        return campos;
    }
}
