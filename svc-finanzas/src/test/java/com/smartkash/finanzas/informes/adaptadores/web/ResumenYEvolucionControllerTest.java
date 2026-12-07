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
import java.time.YearMonth;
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
 * Pruebas HTTP del resumen del mes y de la evolución de doce meses contra PostgreSQL real.
 * Ingresos por su importe y gastos desde sus líneas; solo cuentan los movimientos efectivos.
 */
@SpringBootTest
class ResumenYEvolucionControllerTest extends PruebaConContenedores {

    private static final String RESUMEN = "/api/v1/dashboard/resumen";
    private static final String EVOLUCION = "/api/v1/dashboard/evolucion";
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
    private final UUID luis = UUID.randomUUID();
    private UUID salario;
    private UUID mercado;
    private UUID aseo;

    /**
     * Escenario de Ana:
     * <ul>
     *   <li>Cuentas activas con saldo inicial de 1.000.000 y 500.000, y una archivada.</li>
     *   <li>{@link #MES}: ingresos 2.000.000 + 1.000.000; un gasto con líneas de 1.500.000 y 600.000.</li>
     *   <li>Meses previos: gastos de 2.000.000, 1.500.000 y 1.750.000; un ingreso de 500.000 el mes anterior.</li>
     *   <li>No cuentan: un gasto y un ingreso anulados en {@link #MES}, otro gasto anulado hace seis
     *       meses y los movimientos de Luis.</li>
     * </ul>
     */
    @BeforeEach
    void preparar() throws Exception {
        mvc = MockMvcBuilders.webAppContextSetup(contexto).apply(springSecurity()).build();
        salario = categoria(ana, "INGRESO", "Salario");
        mercado = categoria(ana, "GASTO", "Mercado");
        aseo = categoria(ana, "GASTO", "Aseo");
        cuenta(ana, "Efectivo", "1000000", false);
        cuenta(ana, "Ahorros", "500000", false);
        cuenta(ana, "Antigua", "999999", true);

        ingreso(ana, salario, MES.atDay(1), "2000000");
        ingreso(ana, salario, MES.atDay(15), "1000000");
        gasto(ana, MES.atDay(5), linea("Mercado del mes", "1500000", mercado), linea("Aseo", "600000", aseo));
        anular(gasto(ana, MES.atDay(6), linea("Televisor", "999000", mercado)));
        anular(ingreso(ana, salario, MES.atDay(7), "777000"));

        gasto(ana, MES.minusMonths(3).atDay(10), linea("Compra", "2000000", mercado));
        gasto(ana, MES.minusMonths(2).atDay(10), linea("Compra", "1500000", mercado));
        gasto(ana, MES.minusMonths(1).atDay(10), linea("Compra", "1750000", mercado));
        ingreso(ana, salario, MES.minusMonths(1).atDay(1), "500000");
        anular(gasto(ana, MES.minusMonths(6).atDay(10), linea("Anulada", "300000", mercado)));

        UUID mercadoDeLuis = categoria(luis, "GASTO", "Mercado");
        gasto(luis, MES.atDay(5), linea("Arroz", "777777", mercadoDeLuis));
    }

    // ---------- Seguridad y parámetros ----------

    @Test
    void sin_token_responde_401() throws Exception {
        assertThat(mvc.perform(get(RESUMEN).param("mes", MES.toString())).andReturn().getResponse().getStatus())
                .isEqualTo(401);
        assertThat(mvc.perform(get(EVOLUCION).param("mes", MES.toString())).andReturn().getResponse().getStatus())
                .isEqualTo(401);
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {RESUMEN, EVOLUCION})
    void sin_mes_o_con_un_mes_mal_escrito_responde_400(String ruta) throws Exception {
        MvcResult sinMes = mvc.perform(get(ruta).with(tokenDe(ana))).andReturn();
        MvcResult malEscrito = mvc.perform(get(ruta).with(tokenDe(ana)).param("mes", "2026-13")).andReturn();

        assertThat(sinMes.getResponse().getStatus()).isEqualTo(400);
        assertThat(sinMes.getResponse().getContentType()).startsWith(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        assertThat(malEscrito.getResponse().getStatus()).isEqualTo(400);
    }

    // ---------- Resumen ----------

    @Test
    void el_resumen_da_ingresos_gastos_y_balance_del_mes_y_el_saldo_de_las_cuentas_activas() throws Exception {
        MvcResult resultado = consultar(RESUMEN, ana, MES);

        assertThat(resultado.getResponse().getStatus()).isEqualTo(200);
        JsonNode resumen = cuerpo(resultado);
        assertThat(campos(resumen)).containsExactlyInAnyOrder("mes", "ingresos", "gastos", "balance",
                "saldoCalculadoTotal", "disponibleTrasCompromisos", "cuotasPendientesMes",
                "recurrentesPendientesMes", "datosDeudasDisponibles", "sinDatos");
        assertThat(resumen.get("mes").asString()).isEqualTo(MES.toString());
        assertThat(decimal(resumen, "ingresos")).isEqualTo("3000000.00");
        assertThat(decimal(resumen, "gastos")).isEqualTo("2100000.00");
        assertThat(decimal(resumen, "balance")).isEqualTo("900000.00");
        assertThat(decimal(resumen, "saldoCalculadoTotal")).isEqualTo("1500000.00");
        assertThat(decimal(resumen, "recurrentesPendientesMes")).isEqualTo("0.00");
        assertThat(resumen.get("cuotasPendientesMes").isNull()).isTrue();
        assertThat(resumen.get("disponibleTrasCompromisos").isNull()).isTrue();
        assertThat(resumen.get("datosDeudasDisponibles").asBoolean()).isFalse();
        assertThat(resumen.get("sinDatos").asBoolean()).isFalse();
    }

    @Test
    void un_mes_sin_movimientos_marca_sin_datos() throws Exception {
        JsonNode resumen = cuerpo(consultar(RESUMEN, ana, MES.minusMonths(6)));

        assertThat(resumen.get("sinDatos").asBoolean()).isTrue();
        assertThat(decimal(resumen, "ingresos")).isEqualTo("0.00");
        assertThat(decimal(resumen, "gastos")).isEqualTo("0.00");
        assertThat(decimal(resumen, "balance")).isEqualTo("0.00");
    }

    @Test
    void el_resumen_de_otro_usuario_solo_ve_lo_suyo() throws Exception {
        JsonNode resumen = cuerpo(consultar(RESUMEN, luis, MES));

        assertThat(decimal(resumen, "ingresos")).isEqualTo("0.00");
        assertThat(decimal(resumen, "gastos")).isEqualTo("777777.00");
        assertThat(decimal(resumen, "balance")).isEqualTo("-777777.00");
        assertThat(decimal(resumen, "saldoCalculadoTotal")).isEqualTo("0.00");
    }

    // ---------- Evolución ----------

    @Test
    void la_evolucion_da_doce_meses_hasta_el_indicado_con_sus_variaciones() throws Exception {
        MvcResult resultado = consultar(EVOLUCION, ana, MES);

        assertThat(resultado.getResponse().getStatus()).isEqualTo(200);
        JsonNode evolucion = cuerpo(resultado);
        assertThat(campos(evolucion)).containsExactlyInAnyOrder("meses", "variacionMesAnterior",
                "variacionPromedio3Meses");
        JsonNode meses = evolucion.get("meses");
        assertThat(meses).hasSize(12);
        assertThat(meses.get(0).get("mes").asString()).isEqualTo(MES.minusMonths(11).toString());

        JsonNode actual = meses.get(11);
        assertThat(campos(actual)).containsExactlyInAnyOrder("mes", "ingresos", "gastos", "sinRegistros");
        assertThat(actual.get("mes").asString()).isEqualTo(MES.toString());
        assertThat(decimal(actual, "ingresos")).isEqualTo("3000000.00");
        assertThat(decimal(actual, "gastos")).isEqualTo("2100000.00");
        assertThat(actual.get("sinRegistros").asBoolean()).isFalse();

        JsonNode anterior = meses.get(10);
        assertThat(decimal(anterior, "ingresos")).isEqualTo("500000.00");
        assertThat(decimal(anterior, "gastos")).isEqualTo("1750000.00");

        assertThat(decimal(evolucion, "variacionMesAnterior")).isEqualTo("20.00");
        assertThat(decimal(evolucion, "variacionPromedio3Meses")).isEqualTo("20.00");
    }

    @Test
    void los_meses_sin_movimientos_efectivos_salen_en_cero_y_marcados() throws Exception {
        JsonNode meses = cuerpo(consultar(EVOLUCION, ana, MES)).get("meses");

        JsonNode conSoloUnAnulado = meses.get(5);
        assertThat(conSoloUnAnulado.get("mes").asString()).isEqualTo(MES.minusMonths(6).toString());
        assertThat(decimal(conSoloUnAnulado, "gastos")).isEqualTo("0.00");
        assertThat(conSoloUnAnulado.get("sinRegistros").asBoolean()).isTrue();
        assertThat(meses.get(0).get("sinRegistros").asBoolean()).isTrue();
    }

    @Test
    void sin_gasto_el_mes_anterior_la_variacion_es_nula() throws Exception {
        JsonNode evolucion = cuerpo(consultar(EVOLUCION, ana, MES.minusMonths(3)));

        assertThat(evolucion.get("variacionMesAnterior").isNull()).isTrue();
        assertThat(evolucion.get("variacionPromedio3Meses").isNull()).isTrue();
    }

    @Test
    void la_evolucion_de_otro_usuario_solo_ve_lo_suyo() throws Exception {
        JsonNode meses = cuerpo(consultar(EVOLUCION, luis, MES)).get("meses");

        assertThat(decimal(meses.get(11), "gastos")).isEqualTo("777777.00");
        assertThat(decimal(meses.get(10), "gastos")).isEqualTo("0.00");
    }

    // ---------- Ayudas ----------

    private MvcResult consultar(String ruta, UUID usuario, YearMonth mes) throws Exception {
        return mvc.perform(get(ruta).with(tokenDe(usuario)).param("mes", mes.toString())).andReturn();
    }

    private String ingreso(UUID usuario, UUID categoria, LocalDate fecha, String importe) throws Exception {
        return registrar(usuario, """
                {"tipo": "INGRESO", "importe": %s, "fecha": "%s", "categoriaId": "%s", "descripcion": "Ingreso"}
                """.formatted(importe, fecha, categoria));
    }

    private String gasto(UUID usuario, LocalDate fecha, String... lineas) throws Exception {
        return registrar(usuario, """
                {"tipo": "GASTO", "fecha": "%s", "comercio": "Éxito", "categoriaComercioId": "%s", "lineas": [%s]}
                """.formatted(fecha, categoriaDeGasto(usuario), String.join(", ", lineas)));
    }

    private UUID categoriaDeGasto(UUID usuario) {
        return usuario.equals(ana) ? mercado
                : jdbc.queryForObject("SELECT id FROM categorias WHERE usuario_ref = ? AND tipo = 'GASTO' LIMIT 1",
                        UUID.class, usuario);
    }

    private static String linea(String descripcion, String valorTotal, UUID categoria) {
        return "{\"descripcion\": \"%s\", \"valorTotal\": %s, \"categoriaId\": \"%s\"}"
                .formatted(descripcion, valorTotal, categoria);
    }

    private String registrar(UUID usuario, String json) throws Exception {
        MvcResult resultado = mvc.perform(post("/api/v1/movimientos").with(tokenDe(usuario))
                .contentType(MediaType.APPLICATION_JSON).content(json)).andReturn();
        assertThat(resultado.getResponse().getStatus()).isEqualTo(201);
        return cuerpo(resultado).get("id").asString();
    }

    private void anular(String id) throws Exception {
        MvcResult resultado = mvc.perform(post("/api/v1/movimientos/" + id + "/anulacion").with(tokenDe(ana))
                .contentType(MediaType.APPLICATION_JSON).content("{\"motivo\": \"Prueba\"}")).andReturn();
        assertThat(resultado.getResponse().getStatus()).isEqualTo(200);
    }

    private UUID categoria(UUID usuario, String tipo, String nombre) {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO categorias (id, usuario_ref, tipo, nombre) VALUES (?, ?, ?, ?)",
                id, usuario, tipo, nombre);
        return id;
    }

    private void cuenta(UUID usuario, String nombre, String saldoInicial, boolean archivada) {
        jdbc.update("""
                INSERT INTO cuentas (id, usuario_ref, tipo, nombre, saldo_inicial, fecha_inicio, archivada)
                VALUES (?, ?, 'AHORROS', ?, ?, ?, ?)""",
                UUID.randomUUID(), usuario, nombre, new BigDecimal(saldoInicial), MES.atDay(1), archivada);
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

    private static List<String> campos(JsonNode nodo) {
        List<String> campos = new ArrayList<>();
        nodo.propertyNames().forEach(campos::add);
        return campos;
    }
}
