package com.smartkash.finanzas.sugerencias.adaptadores.web;

import com.smartkash.finanzas.PruebaConContenedores;
import com.smartkash.finanzas.sugerencias.dominio.RespuestaDelProveedor;
import com.smartkash.finanzas.sugerencias.dominio.SolicitudAlProveedor;
import com.smartkash.finanzas.sugerencias.puertos.ProveedorDeSugerencias;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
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
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * Pruebas HTTP de la sugerencia de categoría contra PostgreSQL real, con el consentimiento de IA
 * concedido por configuración y el proveedor simulado espiado para contar sus llamadas y ver lo
 * que recibe.
 *
 * <p>Cubren el orden de clasificación (la regla del comercio evita la IA), que sugerir no
 * modifica ningún dato, la minimización de lo enviado al proveedor, la cuota diaria, el
 * aislamiento entre usuarios, el lote y los fallos del proveedor.</p>
 */
@SpringBootTest(properties = {
        "smartkash.ia.consentimiento=concedido",
        "smartkash.ia.tiempo-maximo=500ms"})
class SugerenciasControllerTest extends PruebaConContenedores {

    private static final String RUTA_UNA = "/api/v1/movimientos/sugerencia";
    private static final String RUTA_LOTE = "/api/v1/movimientos/sugerencias";
    private static final int CUOTA_DIARIA = 30;
    /** Lee los decimales tal como llegan, sin pasar por double ni quitar ceros finales. */
    private static final JsonMapper JSON = JsonMapper.builder()
            .enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS)
            .disable(JsonNodeFeature.STRIP_TRAILING_BIGDECIMAL_ZEROES)
            .build();

    @Autowired
    private WebApplicationContext contexto;

    @Autowired
    private JdbcTemplate jdbc;

    @MockitoSpyBean
    private ProveedorDeSugerencias proveedor;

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
        assertThat(mvc.perform(get(RUTA_UNA).param("descripcion", "Uber").param("importe", "1000")
                .param("tipo", "GASTO")).andReturn().getResponse().getStatus()).isEqualTo(401);
        assertThat(mvc.perform(post(RUTA_LOTE).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andReturn().getResponse().getStatus()).isEqualTo(401);
        verify(proveedor, never()).sugerir(any());
    }

    // ---------- Orden de clasificación ----------

    @Test
    void con_regla_del_comercio_responde_la_regla_sin_llamar_al_proveedor() throws Exception {
        Map<String, UUID> categorias = sembrarCategorias(ana);
        insertarComercio(ana, "Uber", categorias.get("Mercado"));

        JsonNode sugerencia = cuerpo(sugerir(ana, "Uber al aeropuerto", "uber", "18500.00", "GASTO"));

        assertThat(campos(sugerencia)).containsExactlyInAnyOrder("categoriaId", "origen", "confianza");
        assertThat(sugerencia.get("categoriaId").asString()).isEqualTo(categorias.get("Mercado").toString());
        assertThat(sugerencia.get("origen").asString()).isEqualTo("REGLA_USUARIO");
        assertThat(decimal(sugerencia, "confianza")).isEqualTo("1.00");
        verify(proveedor, never()).sugerir(any());
        assertThat(usoDeIa(ana)).isZero();
    }

    @Test
    void sin_regla_responde_la_categoria_que_elige_la_ia_entre_las_del_usuario() throws Exception {
        Map<String, UUID> categorias = sembrarCategorias(ana);

        MvcResult resultado = sugerir(ana, "Uber al aeropuerto", null, "18500.00", "GASTO");

        assertThat(resultado.getResponse().getStatus()).isEqualTo(200);
        JsonNode sugerencia = cuerpo(resultado);
        assertThat(sugerencia.get("categoriaId").asString()).isEqualTo(categorias.get("Transporte").toString());
        assertThat(sugerencia.get("origen").asString()).isEqualTo("IA");
        assertThat(decimal(sugerencia, "confianza")).isEqualTo("0.55");
        verify(proveedor, times(1)).sugerir(any());
        assertThat(usoDeIa(ana)).isEqualTo(1);
    }

    @Test
    void sin_coincidencias_responde_ninguna_con_categoria_y_confianza_nulas() throws Exception {
        sembrarCategorias(ana);

        JsonNode sugerencia = cuerpo(sugerir(ana, "Pago varios xyzzy", null, "1000", "GASTO"));

        assertThat(sugerencia.get("origen").asString()).isEqualTo("NINGUNA");
        assertThat(sugerencia.get("categoriaId").isNull()).isTrue();
        assertThat(sugerencia.get("confianza").isNull()).isTrue();
    }

    @Test
    void sin_categorias_del_tipo_responde_ninguna_sin_llamar_al_proveedor() throws Exception {
        JsonNode sugerencia = cuerpo(sugerir(ana, "Uber al aeropuerto", null, "18500", "GASTO"));

        assertThat(sugerencia.get("origen").asString()).isEqualTo("NINGUNA");
        verify(proveedor, never()).sugerir(any());
    }

    // ---------- Sugerir no modifica datos ----------

    @Test
    void sugerir_no_cambia_la_categoria_de_movimientos_ni_comercios_ni_crea_datos() throws Exception {
        Map<String, UUID> categorias = sembrarCategorias(ana);
        UUID comercio = insertarComercio(ana, "Tienda del barrio", categorias.get("Mercado"));
        UUID linea = insertarGastoConUnaLinea(ana, comercio, categorias.get("Mercado"));
        Map<String, Integer> antes = conteos();

        JsonNode porIa = cuerpo(sugerir(ana, "Uber al aeropuerto", null, "18500", "GASTO"));
        JsonNode porRegla = cuerpo(sugerir(ana, "Compra", "Tienda del barrio", "18500", "GASTO"));

        assertThat(porIa.get("categoriaId").asString()).isEqualTo(categorias.get("Transporte").toString());
        assertThat(porRegla.get("origen").asString()).isEqualTo("REGLA_USUARIO");
        assertThat(jdbc.queryForObject("SELECT categoria_id FROM lineas_movimiento WHERE id = ?", UUID.class, linea))
                .isEqualTo(categorias.get("Mercado"));
        assertThat(jdbc.queryForObject("SELECT categoria_id FROM comercios WHERE id = ?", UUID.class, comercio))
                .isEqualTo(categorias.get("Mercado"));
        assertThat(conteos()).isEqualTo(antes);
    }

    // ---------- Minimización de datos ----------

    @Test
    void al_proveedor_no_llegan_correos_telefonos_ni_documentos_y_el_importe_va_redondeado() throws Exception {
        sembrarCategorias(ana);
        ArgumentCaptor<SolicitudAlProveedor> enviada = ArgumentCaptor.forClass(SolicitudAlProveedor.class);

        sugerir(ana, "Uber de ana.perez@correo.com cel 300 123 4567 cédula 1020304050",
                "Taxi 3109876543", "25370.00", "GASTO");

        verify(proveedor).sugerir(enviada.capture());
        SolicitudAlProveedor solicitud = enviada.getValue();
        String texto = solicitud.descripcion() + " " + solicitud.comercio();
        assertThat(texto).doesNotContain("ana.perez", "@", "300 123 4567", "3109876543", "1020304050")
                .contains("[correo]", "[teléfono]", "[número]");
        assertThat(solicitud.importeAproximado()).isEqualByComparingTo(new BigDecimal("25000"));
        assertThat(solicitud.candidatas()).isNotEmpty();
    }

    // ---------- Cuota diaria ----------

    @Test
    void la_solicitud_31_del_dia_no_llega_al_proveedor_y_responde_ninguna() throws Exception {
        sembrarCategorias(ana);
        for (int i = 0; i < CUOTA_DIARIA; i++) {
            assertThat(cuerpo(sugerir(ana, "Uber " + i, null, "1000", "GASTO")).get("origen").asString())
                    .isEqualTo("IA");
        }

        MvcResult resultado = sugerir(ana, "Uber al aeropuerto", null, "1000", "GASTO");

        assertThat(resultado.getResponse().getStatus()).isEqualTo(200);
        assertThat(cuerpo(resultado).get("origen").asString()).isEqualTo("NINGUNA");
        verify(proveedor, times(CUOTA_DIARIA)).sugerir(any());
        assertThat(usoDeIa(ana)).isEqualTo(CUOTA_DIARIA);
    }

    @Test
    void con_la_cuota_agotada_la_regla_del_comercio_sigue_funcionando() throws Exception {
        Map<String, UUID> categorias = sembrarCategorias(ana);
        insertarComercio(ana, "Didi", categorias.get("Transporte"));
        agotarCuota(ana);

        JsonNode sugerencia = cuerpo(sugerir(ana, "Viaje", "Didi", "1000", "GASTO"));

        assertThat(sugerencia.get("origen").asString()).isEqualTo("REGLA_USUARIO");
        verify(proveedor, never()).sugerir(any());
    }

    // ---------- Aislamiento entre usuarios ----------

    @Test
    void la_regla_y_la_cuota_de_un_usuario_no_afectan_a_otro() throws Exception {
        Map<String, UUID> deAna = sembrarCategorias(ana);
        Map<String, UUID> deLuis = sembrarCategorias(luis);
        insertarComercio(ana, "Uber", deAna.get("Mercado"));
        agotarCuota(ana);

        JsonNode sugerencia = cuerpo(sugerir(luis, "Uber al aeropuerto", "Uber", "1000", "GASTO"));

        assertThat(sugerencia.get("origen").asString()).isEqualTo("IA");
        assertThat(sugerencia.get("categoriaId").asString()).isEqualTo(deLuis.get("Transporte").toString());
        verify(proveedor, times(1)).sugerir(any());
        assertThat(usoDeIa(luis)).isEqualTo(1);
    }

    @Test
    void se_descarta_la_categoria_de_otro_usuario_aunque_la_devuelva_el_proveedor() throws Exception {
        sembrarCategorias(ana);
        UUID ajena = sembrarCategorias(luis).get("Transporte");
        doReturn(Optional.of(new RespuestaDelProveedor(ajena, new BigDecimal("0.90")))).when(proveedor).sugerir(any());

        JsonNode sugerencia = cuerpo(sugerir(ana, "Uber al aeropuerto", null, "1000", "GASTO"));

        assertThat(sugerencia.get("origen").asString()).isEqualTo("NINGUNA");
        assertThat(sugerencia.get("categoriaId").isNull()).isTrue();
    }

    @Test
    void se_descarta_una_categoria_propia_de_otro_tipo() throws Exception {
        UUID salario = sembrarCategorias(ana).get("Salario");
        doReturn(Optional.of(new RespuestaDelProveedor(salario, new BigDecimal("0.90")))).when(proveedor).sugerir(any());

        JsonNode sugerencia = cuerpo(sugerir(ana, "Uber al aeropuerto", null, "1000", "GASTO"));

        assertThat(sugerencia.get("origen").asString()).isEqualTo("NINGUNA");
    }

    // ---------- Fallos del proveedor ----------

    @Test
    void si_el_proveedor_falla_responde_200_ninguna() throws Exception {
        sembrarCategorias(ana);
        doThrow(new IllegalStateException("Proveedor caído")).when(proveedor).sugerir(any());

        MvcResult resultado = sugerir(ana, "Uber al aeropuerto", null, "1000", "GASTO");

        assertThat(resultado.getResponse().getStatus()).isEqualTo(200);
        assertThat(cuerpo(resultado).get("origen").asString()).isEqualTo("NINGUNA");
    }

    @Test
    void si_el_proveedor_tarda_mas_del_tiempo_maximo_responde_ninguna_sin_esperarlo() throws Exception {
        sembrarCategorias(ana);
        doAnswer(invocacion -> {
            Thread.sleep(5_000);
            return Optional.empty();
        }).when(proveedor).sugerir(any());

        long inicio = System.nanoTime();
        MvcResult resultado = sugerir(ana, "Uber al aeropuerto", null, "1000", "GASTO");
        long milisegundos = (System.nanoTime() - inicio) / 1_000_000;

        assertThat(resultado.getResponse().getStatus()).isEqualTo(200);
        assertThat(cuerpo(resultado).get("origen").asString()).isEqualTo("NINGUNA");
        assertThat(milisegundos).isLessThan(3_000);
    }

    // ---------- Validación de la consulta ----------

    @ParameterizedTest
    @ValueSource(strings = {
            "descripcion=&importe=1000&tipo=GASTO",
            "importe=1000&tipo=GASTO",
            "descripcion=Uber&tipo=GASTO",
            "descripcion=Uber&importe=0&tipo=GASTO",
            "descripcion=Uber&importe=0.00&tipo=GASTO",
            "descripcion=Uber&importe=-5&tipo=GASTO",
            "descripcion=Uber&importe=10.001&tipo=GASTO",
            "descripcion=Uber&importe=1e3&tipo=GASTO",
            "descripcion=Uber&importe=1234567890123&tipo=GASTO",
            "descripcion=Uber&importe=1000",
            "descripcion=Uber&importe=1000&tipo=AHORRO",
            "descripcion=Uber&importe=1000&tipo=GASTO&comercio="
    })
    void una_consulta_invalida_responde_400_de_validacion(String parametros) throws Exception {
        MvcResult resultado = mvc.perform(get(RUTA_UNA + "?" + parametros).with(tokenDe(ana))).andReturn();

        assertThat(resultado.getResponse().getStatus()).isEqualTo(400);
        assertThat(cuerpo(resultado).get("type").asString()).isEqualTo("/problemas/validacion");
        verify(proveedor, never()).sugerir(any());
    }

    @Test
    void una_descripcion_de_mas_de_140_caracteres_responde_400_con_el_campo() throws Exception {
        MvcResult resultado = sugerir(ana, "a".repeat(141), null, "1000", "GASTO");

        assertThat(resultado.getResponse().getStatus()).isEqualTo(400);
        assertThat(cuerpo(resultado).get("errores").get(0).get("campo").asString()).isEqualTo("descripcion");
    }

    // ---------- Lote ----------

    @Test
    void el_lote_responde_un_resultado_por_elemento_en_el_mismo_orden_con_origenes_mezclados() throws Exception {
        Map<String, UUID> categorias = sembrarCategorias(ana);
        insertarComercio(ana, "Carulla", categorias.get("Mercado"));
        String cuerpo = lote(List.of(
                elemento("linea-3", "Bolsa de frutas", "Carulla", "12000.50", "GASTO"),
                elemento("linea-1", "Uber al aeropuerto", null, "18500", "GASTO"),
                elemento("linea-2", "Pago varios xyzzy", null, "500", "GASTO")));

        MvcResult resultado = enviarLote(ana, cuerpo);

        assertThat(resultado.getResponse().getStatus()).isEqualTo(200);
        JsonNode respuesta = cuerpo(resultado);
        assertThat(campos(respuesta)).containsExactly("resultados");
        JsonNode resultados = respuesta.get("resultados");
        assertThat(resultados).hasSize(3);
        assertThat(campos(resultados.get(0))).containsExactlyInAnyOrder("clave", "categoriaId", "origen", "confianza");
        assertThat(claves(resultados)).containsExactly("linea-3", "linea-1", "linea-2");
        assertThat(resultados.get(0).get("origen").asString()).isEqualTo("REGLA_USUARIO");
        assertThat(resultados.get(0).get("categoriaId").asString()).isEqualTo(categorias.get("Mercado").toString());
        assertThat(resultados.get(1).get("origen").asString()).isEqualTo("IA");
        assertThat(resultados.get(1).get("categoriaId").asString()).isEqualTo(categorias.get("Transporte").toString());
        assertThat(resultados.get(2).get("origen").asString()).isEqualTo("NINGUNA");
        assertThat(resultados.get(2).get("categoriaId").isNull()).isTrue();
        verify(proveedor, times(2)).sugerir(any());
    }

    @Test
    void un_lote_de_50_se_acepta_y_solo_los_30_primeros_pendientes_llegan_al_proveedor() throws Exception {
        sembrarCategorias(ana);
        List<String> elementos = IntStream.rangeClosed(1, 50)
                .mapToObj(i -> elemento("l" + i, "Uber viaje " + i, null, "1000", "GASTO"))
                .toList();

        MvcResult resultado = enviarLote(ana, lote(elementos));

        assertThat(resultado.getResponse().getStatus()).isEqualTo(200);
        JsonNode resultados = cuerpo(resultado).get("resultados");
        assertThat(resultados).hasSize(50);
        assertThat(claves(resultados)).containsExactlyElementsOf(
                IntStream.rangeClosed(1, 50).mapToObj(i -> "l" + i).toList());
        for (int i = 0; i < 50; i++) {
            assertThat(resultados.get(i).get("origen").asString()).as("elemento %d", i + 1)
                    .isEqualTo(i < CUOTA_DIARIA ? "IA" : "NINGUNA");
        }
        verify(proveedor, times(CUOTA_DIARIA)).sugerir(any());
        assertThat(usoDeIa(ana)).isEqualTo(CUOTA_DIARIA);
    }

    @Test
    void un_lote_de_51_responde_400_sin_llamar_al_proveedor() throws Exception {
        List<String> elementos = IntStream.rangeClosed(1, 51)
                .mapToObj(i -> elemento("l" + i, "Uber", null, "1000", "GASTO"))
                .toList();

        MvcResult resultado = enviarLote(ana, lote(elementos));

        assertThat(resultado.getResponse().getStatus()).isEqualTo(400);
        assertThat(cuerpo(resultado).get("type").asString()).isEqualTo("/problemas/validacion");
        assertThat(cuerpo(resultado).get("errores").get(0).get("campo").asString()).isEqualTo("elementos");
        verify(proveedor, never()).sugerir(any());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{\"elementos\":[]}",
            "{}",
            "{\"elementos\":null}",
            "{\"elementos\":[null]}",
            "{\"elementos\":[{\"descripcion\":\"Uber\",\"importe\":1000,\"tipo\":\"GASTO\"}]}",
            "{\"elementos\":[{\"clave\":\"\",\"descripcion\":\"Uber\",\"importe\":1000,\"tipo\":\"GASTO\"}]}",
            "{\"elementos\":[{\"clave\":\"aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa\",\"descripcion\":\"Uber\",\"importe\":1000,\"tipo\":\"GASTO\"}]}",
            "{\"elementos\":[{\"clave\":\"a\",\"descripcion\":\" \",\"importe\":1000,\"tipo\":\"GASTO\"}]}",
            "{\"elementos\":[{\"clave\":\"a\",\"descripcion\":\"Uber\",\"importe\":0,\"tipo\":\"GASTO\"}]}",
            "{\"elementos\":[{\"clave\":\"a\",\"descripcion\":\"Uber\",\"importe\":10.001,\"tipo\":\"GASTO\"}]}",
            "{\"elementos\":[{\"clave\":\"a\",\"descripcion\":\"Uber\",\"importe\":1000,\"tipo\":\"AHORRO\"}]}",
            "{\"elementos\":[{\"clave\":\"a\",\"descripcion\":\"Uber\",\"importe\":1000}]}",
            "{\"elementos\":[{\"clave\":\"a\",\"descripcion\":\"Uber\",\"importe\":1000,\"tipo\":\"GASTO\",\"comercio\":\"\"}]}",
            "{\"elementos\":[{\"clave\":\"a\",\"descripcion\":\"Uber\",\"importe\":1000,\"tipo\":\"GASTO\",\"nit\":\"\"}]}",
            "{\"elementos\":[{\"clave\":\"a\",\"descripcion\":\"Uber\",\"importe\":1000,\"tipo\":\"GASTO\",\"categoriaId\":\"x\"}]}",
            "{\"elementos\":[{\"clave\":\"a\",\"descripcion\":\"Uber\",\"importe\":1000,\"tipo\":\"GASTO\"}],\"usuarioId\":\"x\"}"
    })
    void un_lote_invalido_responde_400_de_validacion(String json) throws Exception {
        MvcResult resultado = enviarLote(ana, json);

        assertThat(resultado.getResponse().getStatus()).isEqualTo(400);
        assertThat(cuerpo(resultado).get("type").asString()).isEqualTo("/problemas/validacion");
        verify(proveedor, never()).sugerir(any());
    }

    @Test
    void un_elemento_invalido_indica_su_posicion_en_el_campo() throws Exception {
        String json = lote(List.of(
                elemento("a", "Uber", null, "1000", "GASTO"),
                elemento("b", "a".repeat(501), null, "1000", "GASTO")));

        MvcResult resultado = enviarLote(ana, json);

        assertThat(resultado.getResponse().getStatus()).isEqualTo(400);
        assertThat(cuerpo(resultado).get("errores").get(0).get("campo").asString())
                .isEqualTo("elementos[1].descripcion");
    }

    @Test
    void el_lote_admite_nit_y_el_importe_como_cadena_decimal() throws Exception {
        sembrarCategorias(ana);
        String json = """
                {"elementos":[{"clave":"a","descripcion":"Uber","nit":"900123456","importe":"18500.00","tipo":"GASTO"}]}""";

        MvcResult resultado = enviarLote(ana, json);

        assertThat(resultado.getResponse().getStatus()).isEqualTo(200);
        assertThat(cuerpo(resultado).get("resultados").get(0).get("origen").asString()).isEqualTo("IA");
    }

    // ---------- Ayudas ----------

    private MvcResult sugerir(UUID usuario, String descripcion, String comercio, String importe, String tipo)
            throws Exception {
        MockHttpServletRequestBuilder solicitud = get(RUTA_UNA)
                .param("descripcion", descripcion)
                .param("importe", importe)
                .param("tipo", tipo)
                .with(tokenDe(usuario));
        if (comercio != null) {
            solicitud.param("comercio", comercio);
        }
        return mvc.perform(solicitud).andReturn();
    }

    private MvcResult enviarLote(UUID usuario, String json) throws Exception {
        return mvc.perform(post(RUTA_LOTE).with(tokenDe(usuario))
                .contentType(MediaType.APPLICATION_JSON).content(json)).andReturn();
    }

    /** Agota la cuota del día con sugerencias que van a la IA. */
    private void agotarCuota(UUID usuario) throws Exception {
        List<String> elementos = IntStream.rangeClosed(1, CUOTA_DIARIA)
                .mapToObj(i -> elemento("c" + i, "Uber " + i, null, "1000", "GASTO"))
                .toList();
        assertThat(enviarLote(usuario, lote(elementos)).getResponse().getStatus()).isEqualTo(200);
        assertThat(usoDeIa(usuario)).isEqualTo(CUOTA_DIARIA);
        clearInvocations(proveedor);
    }

    /** Pide las categorías del usuario, lo que siembra las iniciales, y las devuelve por nombre. */
    private Map<String, UUID> sembrarCategorias(UUID usuario) throws Exception {
        JsonNode lista = cuerpo(mvc.perform(get("/api/v1/categorias").with(tokenDe(usuario))).andReturn());
        Map<String, UUID> porNombre = new HashMap<>();
        lista.forEach(categoria -> porNombre.put(
                categoria.get("nombre").asString(), UUID.fromString(categoria.get("id").asString())));
        return porNombre;
    }

    private UUID insertarComercio(UUID usuario, String nombre, UUID categoria) {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO comercios (id, usuario_ref, nombre, categoria_id) VALUES (?, ?, ?, ?)",
                id, usuario, nombre, categoria);
        return id;
    }

    /** Inserta un gasto del comercio con una sola línea; en un gasto la categoría va en sus líneas. */
    private UUID insertarGastoConUnaLinea(UUID usuario, UUID comercio, UUID categoria) {
        UUID movimiento = UUID.randomUUID();
        UUID linea = UUID.randomUUID();
        BigDecimal importe = new BigDecimal("18500.00");
        jdbc.update("""
                INSERT INTO movimientos (id, usuario_ref, tipo, comercio_id, importe, fecha, descripcion)
                VALUES (?, ?, 'GASTO', ?, ?, ?, 'Compra')
                """, movimiento, usuario, comercio, importe, LocalDate.of(2026, 12, 1));
        jdbc.update("""
                INSERT INTO lineas_movimiento (id, usuario_ref, movimiento_id, numero, descripcion, valor_total, categoria_id)
                VALUES (?, ?, ?, 1, 'Compra', ?, ?)
                """, linea, usuario, movimiento, importe, categoria);
        return linea;
    }

    /** Filas de las tablas que una sugerencia nunca debe tocar. */
    private Map<String, Integer> conteos() {
        return List.of("categorias", "comercios", "movimientos", "lineas_movimiento").stream()
                .collect(Collectors.toMap(tabla -> tabla, tabla -> {
                    Integer filas = jdbc.queryForObject("SELECT count(*) FROM " + tabla
                            + " WHERE usuario_ref = ?", Integer.class, ana);
                    return filas == null ? 0 : filas;
                }));
    }

    private int usoDeIa(UUID usuario) {
        Integer total = jdbc.queryForObject("SELECT coalesce(sum(contador), 0) FROM uso_ia WHERE usuario_ref = ?",
                Integer.class, usuario);
        return total == null ? 0 : total;
    }

    private static String elemento(String clave, String descripcion, String comercio, String importe, String tipo) {
        String conComercio = comercio == null ? "" : ",\"comercio\":\"" + comercio + "\"";
        return """
                {"clave":"%s","descripcion":"%s"%s,"importe":%s,"tipo":"%s"}"""
                .formatted(clave, descripcion, conComercio, importe, tipo);
    }

    private static String lote(List<String> elementos) {
        return "{\"elementos\":[" + String.join(",", elementos) + "]}";
    }

    private static RequestPostProcessor tokenDe(UUID usuario) {
        return jwt().jwt(token -> token.subject(usuario.toString()));
    }

    private static JsonNode cuerpo(MvcResult resultado) throws Exception {
        return JSON.readTree(resultado.getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    /** Devuelve el decimal tal cual viene en el JSON, con su escala. */
    private static String decimal(JsonNode nodo, String campo) {
        return nodo.get(campo).decimalValue().toPlainString();
    }

    private static List<String> campos(JsonNode nodo) {
        List<String> nombres = new ArrayList<>();
        nodo.propertyNames().forEach(nombres::add);
        return nombres;
    }

    private static List<String> claves(JsonNode resultados) {
        List<String> claves = new ArrayList<>();
        resultados.forEach(resultado -> claves.add(resultado.get("clave").asString()));
        return claves;
    }
}
