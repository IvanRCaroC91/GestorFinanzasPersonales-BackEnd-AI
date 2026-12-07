package com.smartkash.finanzas.movimientos.adaptadores.web;

import com.smartkash.finanzas.PruebaConContenedores;
import com.smartkash.finanzas.movimientos.dominio.Movimiento;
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
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * Pruebas HTTP de {@code /api/v1/movimientos} contra PostgreSQL real: seguridad, propietario,
 * validación por tipo, reglas de negocio, búsqueda paginada y forma del JSON.
 */
@SpringBootTest
class MovimientosControllerTest extends PruebaConContenedores {

    private static final String RUTA = "/api/v1/movimientos";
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
    void sin_token_responde_401_en_todas_las_operaciones() throws Exception {
        String id = UUID.randomUUID().toString();

        assertThat(estado(get(RUTA))).isEqualTo(401);
        assertThat(estado(get(RUTA + "/" + id))).isEqualTo(401);
        assertThat(estado(post(RUTA).contentType(MediaType.APPLICATION_JSON)
                .content(ingreso(UUID.randomUUID(), "10", AYER)))).isEqualTo(401);
        assertThat(estado(delete(RUTA + "/" + id))).isEqualTo(401);
    }

    // ---------- Registrar un ingreso ----------

    @Test
    void registra_un_ingreso_y_responde_201_con_ubicacion_y_los_campos_del_contrato() throws Exception {
        UUID ana = UUID.randomUUID();
        UUID salario = categoria(ana, "INGRESO", "Salario");

        MvcResult resultado = registrar(ana, ingreso(salario, "4500000", AYER));

        assertThat(resultado.getResponse().getStatus()).isEqualTo(201);
        JsonNode movimiento = cuerpo(resultado);
        assertThat(campos(movimiento)).containsExactlyInAnyOrder("id", "tipo", "importe", "fecha", "categoriaId",
                "descripcion", "comercioId", "comercio", "lineas", "notas", "estado", "motivoAnulacion", "origen",
                "creadoEn", "version");
        String id = movimiento.get("id").asString();
        assertThat(resultado.getResponse().getHeader(HttpHeaders.LOCATION)).isEqualTo(RUTA + "/" + id);
        assertThat(movimiento.get("tipo").asString()).isEqualTo("INGRESO");
        assertThat(texto(resultado)).contains("\"importe\":4500000.00");
        assertThat(movimiento.get("fecha").asString()).isEqualTo(AYER.toString());
        assertThat(movimiento.get("categoriaId").asString()).isEqualTo(salario.toString());
        assertThat(movimiento.get("comercioId").isNull()).isTrue();
        assertThat(movimiento.get("comercio").isNull()).isTrue();
        assertThat(movimiento.get("lineas").isEmpty()).isTrue();
        assertThat(movimiento.get("estado").asString()).isEqualTo("EFECTIVO");
        assertThat(movimiento.get("origen").asString()).isEqualTo("MANUAL");
        assertThat(Instant.parse(movimiento.get("creadoEn").asString())).isBeforeOrEqualTo(Instant.now());
        assertThat(movimiento.get("version").asLong()).isZero();

        Map<String, Object> fila = fila(id);
        assertThat(fila.get("usuario_ref")).isEqualTo(ana);
        assertThat(fila.get("importe")).isEqualTo(new BigDecimal("4500000.00"));
    }

    @Test
    void un_ingreso_con_categoria_de_gasto_responde_400_con_su_codigo() throws Exception {
        UUID ana = UUID.randomUUID();
        UUID mercado = categoria(ana, "GASTO", "Mercado");

        MvcResult resultado = registrar(ana, ingreso(mercado, "10", AYER));

        assertThat(resultado.getResponse().getStatus()).isEqualTo(400);
        JsonNode error = cuerpo(resultado);
        assertThat(error.get("type").asString()).isEqualTo("/problemas/regla-negocio");
        assertThat(error.get("codigo").asString()).isEqualTo("CATEGORIA_NO_ES_DE_INGRESO");
        assertThat(error.get("detail").asString()).isEqualTo("La categoría de un ingreso debe ser de ingreso.");
        assertThat(movimientosDe(ana)).isZero();
    }

    @Test
    void una_fecha_futura_responde_400_con_su_codigo() throws Exception {
        UUID ana = UUID.randomUUID();
        UUID salario = categoria(ana, "INGRESO", "Salario");

        MvcResult resultado = registrar(ana, ingreso(salario, "10", AYER.plusDays(3)));

        assertThat(resultado.getResponse().getStatus()).isEqualTo(400);
        assertThat(cuerpo(resultado).get("codigo").asString()).isEqualTo("FECHA_FUTURA");
        assertThat(movimientosDe(ana)).isZero();
    }

    @Test
    void una_categoria_ajena_y_una_inexistente_responden_el_mismo_404() throws Exception {
        UUID ana = UUID.randomUUID();
        UUID deLuis = categoria(UUID.randomUUID(), "INGRESO", "Salario");

        MvcResult ajena = registrar(ana, ingreso(deLuis, "10", AYER));
        MvcResult inexistente = registrar(ana, ingreso(UUID.randomUUID(), "10", AYER));

        assertThat(ajena.getResponse().getStatus()).isEqualTo(404);
        assertThat(cuerpo(ajena).get("detail").asString()).isEqualTo("No encontramos esa categoría.");
        assertThat(sinInstancia(cuerpo(inexistente))).isEqualTo(sinInstancia(cuerpo(ajena)));
        assertThat(movimientosDe(ana)).isZero();
    }

    // ---------- Registrar un gasto ----------

    @Test
    void un_gasto_en_un_comercio_nuevo_lo_crea_y_sus_lineas_heredan_su_categoria() throws Exception {
        UUID ana = UUID.randomUUID();
        UUID mercado = categoria(ana, "GASTO", "Mercado");
        UUID aseo = categoria(ana, "GASTO", "Aseo");

        MvcResult resultado = registrar(ana, gasto("  Éxito ", mercado, AYER,
                linea("Arroz", "2", "8500", null), linea("Jabón", null, "12000", aseo)));

        assertThat(resultado.getResponse().getStatus()).isEqualTo(201);
        JsonNode movimiento = cuerpo(resultado);
        assertThat(movimiento.get("tipo").asString()).isEqualTo("GASTO");
        assertThat(texto(resultado)).contains("\"importe\":20500.00");
        assertThat(movimiento.get("categoriaId").isNull()).isTrue();
        assertThat(movimiento.get("comercio").asString()).isEqualTo("Éxito");
        assertThat(movimiento.get("descripcion").asString()).isEqualTo("Éxito");

        JsonNode lineas = movimiento.get("lineas");
        assertThat(lineas).hasSize(2);
        assertThat(campos(lineas.get(0)))
                .containsExactlyInAnyOrder("id", "numero", "descripcion", "cantidad", "valorTotal", "categoriaId");
        assertThat(lineas.get(0).get("numero").asInt()).isEqualTo(1);
        assertThat(lineas.get(0).get("categoriaId").asString()).isEqualTo(mercado.toString());
        assertThat(lineas.get(1).get("numero").asInt()).isEqualTo(2);
        assertThat(lineas.get(1).get("categoriaId").asString()).isEqualTo(aseo.toString());
        assertThat(texto(resultado)).contains("\"cantidad\":2.000").contains("\"cantidad\":1.000");

        Map<String, Object> comercio = jdbc.queryForMap(
                "SELECT id, usuario_ref, nombre, categoria_id FROM comercios WHERE id = ?",
                UUID.fromString(movimiento.get("comercioId").asString()));
        assertThat(comercio).containsEntry("usuario_ref", ana).containsEntry("nombre", "Éxito")
                .containsEntry("categoria_id", mercado);
        assertThat(lineasDe(movimiento.get("id").asString())).isEqualTo(2);
    }

    @Test
    void un_gasto_en_un_comercio_existente_ignora_la_categoria_enviada_para_el_comercio() throws Exception {
        UUID ana = UUID.randomUUID();
        UUID mercado = categoria(ana, "GASTO", "Mercado");
        UUID aseo = categoria(ana, "GASTO", "Aseo");
        String primero = cuerpo(registrar(ana, gasto("Éxito", mercado, AYER, linea("Arroz", null, "100", null))))
                .get("comercioId").asString();

        JsonNode segundo = cuerpo(registrar(ana, gasto("ÉXITO", aseo, AYER, linea("Leche", null, "50", null))));

        assertThat(segundo.get("comercioId").asString()).isEqualTo(primero);
        assertThat(segundo.get("lineas").get(0).get("categoriaId").asString()).isEqualTo(mercado.toString());
        assertThat(comerciosDe(ana)).isEqualTo(1);
    }

    @Test
    void un_comercio_nuevo_sin_categoria_responde_400_y_no_crea_nada() throws Exception {
        UUID ana = UUID.randomUUID();

        MvcResult resultado = registrar(ana, gasto("Éxito", null, AYER, linea("Arroz", null, "100", null)));

        assertThat(resultado.getResponse().getStatus()).isEqualTo(400);
        assertThat(cuerpo(resultado).get("codigo").asString()).isEqualTo("CATEGORIA_DEL_COMERCIO_OBLIGATORIA");
        assertThat(comerciosDe(ana)).isZero();
        assertThat(movimientosDe(ana)).isZero();
    }

    @Test
    void una_linea_con_categoria_de_ingreso_responde_400_y_no_crea_el_comercio() throws Exception {
        UUID ana = UUID.randomUUID();
        UUID mercado = categoria(ana, "GASTO", "Mercado");
        UUID salario = categoria(ana, "INGRESO", "Salario");

        MvcResult resultado = registrar(ana, gasto("Éxito", mercado, AYER, linea("Arroz", null, "100", salario)));

        assertThat(resultado.getResponse().getStatus()).isEqualTo(400);
        assertThat(cuerpo(resultado).get("codigo").asString()).isEqualTo("CATEGORIA_NO_ES_DE_GASTO");
        assertThat(comerciosDe(ana)).isZero();
    }

    // ---------- Validación ----------

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', textBlock = """
            sin tipo                 | {"fecha": "AYER", "importe": 10, "categoriaId": "SAL", "descripcion": "Pago"}                    | tipo: El tipo es obligatorio
            sin fecha                | {"tipo": "INGRESO", "importe": 10, "categoriaId": "SAL", "descripcion": "Pago"}                  | fecha: La fecha es obligatoria
            ingreso sin importe      | {"tipo": "INGRESO", "fecha": "AYER", "categoriaId": "SAL", "descripcion": "Pago"}                | importe: El importe es obligatorio en un ingreso
            ingreso sin categoria    | {"tipo": "INGRESO", "fecha": "AYER", "importe": 10, "descripcion": "Pago"}                       | categoriaId: La categoría es obligatoria en un ingreso
            ingreso sin descripcion  | {"tipo": "INGRESO", "fecha": "AYER", "importe": 10, "categoriaId": "SAL", "descripcion": "  "}   | descripcion: La descripción es obligatoria en un ingreso
            ingreso con comercio     | {"tipo": "INGRESO", "fecha": "AYER", "importe": 10, "categoriaId": "SAL", "descripcion": "Pago", "comercio": "Éxito"}       | comercio: Un ingreso no lleva comercio
            ingreso con su categoria | {"tipo": "INGRESO", "fecha": "AYER", "importe": 10, "categoriaId": "SAL", "descripcion": "Pago", "categoriaComercioId": "CAT"} | categoriaComercioId: Un ingreso no lleva comercio
            ingreso con lineas       | {"tipo": "INGRESO", "fecha": "AYER", "importe": 10, "categoriaId": "SAL", "descripcion": "Pago", "lineas": []}              | lineas: Un ingreso no lleva líneas
            importe cero             | {"tipo": "INGRESO", "fecha": "AYER", "importe": 0, "categoriaId": "SAL", "descripcion": "Pago"}                          | importe: El importe debe ser mayor que cero
            importe con 3 decimales  | {"tipo": "INGRESO", "fecha": "AYER", "importe": 1.505, "categoriaId": "SAL", "descripcion": "Pago"}                      | importe: El importe admite como máximo 12 dígitos enteros y 2 decimales
            descripcion larga        | {"tipo": "INGRESO", "fecha": "AYER", "importe": 10, "categoriaId": "SAL", "descripcion": "D141"}                         | descripcion: La descripción admite como máximo 140 caracteres
            notas largas             | {"tipo": "INGRESO", "fecha": "AYER", "importe": 10, "categoriaId": "SAL", "descripcion": "Pago", "notas": "N501"}        | notas: Las notas admiten como máximo 500 caracteres
            gasto sin comercio       | {"tipo": "GASTO", "fecha": "AYER", "lineas": [LINEA]}                                                                     | comercio: El comercio es obligatorio en un gasto
            comercio largo           | {"tipo": "GASTO", "fecha": "AYER", "comercio": "C101", "categoriaComercioId": "CAT", "lineas": [LINEA]}                  | comercio: El comercio admite como máximo 100 caracteres
            gasto sin lineas         | {"tipo": "GASTO", "fecha": "AYER", "comercio": "Éxito", "categoriaComercioId": "CAT"}                                     | lineas: Un gasto lleva al menos una línea
            gasto con lineas vacias  | {"tipo": "GASTO", "fecha": "AYER", "comercio": "Éxito", "categoriaComercioId": "CAT", "lineas": []}                       | lineas: Un gasto lleva al menos una línea
            gasto con importe        | {"tipo": "GASTO", "fecha": "AYER", "comercio": "Éxito", "categoriaComercioId": "CAT", "importe": 10, "lineas": [LINEA]}   | importe: En un gasto el importe es la suma de las líneas y no se envía
            gasto con categoria      | {"tipo": "GASTO", "fecha": "AYER", "comercio": "Éxito", "categoriaComercioId": "CAT", "categoriaId": "CAT", "lineas": [LINEA]} | categoriaId: En un gasto la categoría va en cada línea
            linea sin descripcion    | {"tipo": "GASTO", "fecha": "AYER", "comercio": "Éxito", "categoriaComercioId": "CAT", "lineas": [{"descripcion": " ", "valorTotal": 10}]}            | lineas[0].descripcion: La descripción de la línea es obligatoria
            linea sin valor          | {"tipo": "GASTO", "fecha": "AYER", "comercio": "Éxito", "categoriaComercioId": "CAT", "lineas": [{"descripcion": "Arroz"}]}                          | lineas[0].valorTotal: El valor de la línea es obligatorio
            linea con valor cero     | {"tipo": "GASTO", "fecha": "AYER", "comercio": "Éxito", "categoriaComercioId": "CAT", "lineas": [{"descripcion": "Arroz", "valorTotal": 0}]}         | lineas[0].valorTotal: El valor de la línea debe ser mayor que cero
            linea con 3 decimales    | {"tipo": "GASTO", "fecha": "AYER", "comercio": "Éxito", "categoriaComercioId": "CAT", "lineas": [{"descripcion": "Arroz", "valorTotal": 1.001}]}     | lineas[0].valorTotal: El valor de la línea admite como máximo 12 dígitos enteros y 2 decimales
            cantidad cero            | {"tipo": "GASTO", "fecha": "AYER", "comercio": "Éxito", "categoriaComercioId": "CAT", "lineas": [{"descripcion": "Arroz", "cantidad": 0, "valorTotal": 10}]}      | lineas[0].cantidad: La cantidad debe ser mayor que cero
            cantidad con 4 decimales | {"tipo": "GASTO", "fecha": "AYER", "comercio": "Éxito", "categoriaComercioId": "CAT", "lineas": [{"descripcion": "Arroz", "cantidad": 1.0001, "valorTotal": 10}]} | lineas[0].cantidad: La cantidad admite como máximo 9 dígitos enteros y 3 decimales
            suma demasiado grande    | {"tipo": "GASTO", "fecha": "AYER", "comercio": "Éxito", "categoriaComercioId": "CAT", "lineas": [{"descripcion": "A", "valorTotal": 999999999999.99}, {"descripcion": "B", "valorTotal": 1}]} | lineas: La suma de las líneas supera el importe máximo
            """)
    void un_dato_fuera_de_las_reglas_responde_400_sin_crear_nada(
            String caso, String json, String error) throws Exception {
        UUID ana = UUID.randomUUID();
        UUID salario = categoria(ana, "INGRESO", "Salario");
        UUID mercado = categoria(ana, "GASTO", "Mercado");

        MvcResult resultado = registrar(ana, json
                .replace("AYER", AYER.toString())
                .replace("SAL", salario.toString())
                .replace("CAT", mercado.toString())
                .replace("LINEA", linea("Arroz", null, "10", null))
                .replace("D141", "d".repeat(141))
                .replace("N501", "n".repeat(501))
                .replace("C101", "c".repeat(101)));

        assertThat(resultado.getResponse().getStatus()).isEqualTo(400);
        assertThat(resultado.getResponse().getContentType()).startsWith(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        assertThat(cuerpo(resultado).get("type").asString()).isEqualTo("/problemas/validacion");
        assertThat(erroresPorCampo(cuerpo(resultado))).containsExactly(error);
        assertThat(movimientosDe(ana)).isZero();
        assertThat(comerciosDe(ana)).isZero();
    }

    @Test
    void un_gasto_con_mas_de_cien_lineas_responde_400() throws Exception {
        UUID ana = UUID.randomUUID();
        UUID mercado = categoria(ana, "GASTO", "Mercado");
        String lineas = IntStream.rangeClosed(1, 101).mapToObj(i -> linea("Producto " + i, null, "1", null))
                .collect(Collectors.joining(", "));

        MvcResult resultado = registrar(ana, """
                {"tipo": "GASTO", "fecha": "%s", "comercio": "Éxito", "categoriaComercioId": "%s", "lineas": [%s]}
                """.formatted(AYER, mercado, lineas));

        assertThat(resultado.getResponse().getStatus()).isEqualTo(400);
        assertThat(erroresPorCampo(cuerpo(resultado))).containsExactly("lineas: Un gasto lleva como máximo 100 líneas");
        assertThat(comerciosDe(ana)).isZero();
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {
            "{\"tipo\": \"TRASPASO\", \"fecha\": \"AYER\", \"importe\": 10, \"categoriaId\": \"SAL\", \"descripcion\": \"Pago\"}",
            "{\"tipo\": \"INGRESO\", \"fecha\": \"05/12/2026\", \"importe\": 10, \"categoriaId\": \"SAL\", \"descripcion\": \"Pago\"}",
            "{\"tipo\": \"INGRESO\", \"fecha\": \"AYER\", \"importe\": 10, \"categoriaId\": \"SAL\", \"descripcion\": \"Pago\", \"usuarioId\": \"OTRO\"}",
            "{\"tipo\": \"INGRESO\", \"fecha\": \"AYER\", \"importe\": 10, \"categoriaId\": \"SAL\", \"descripcion\": \"Pago\", \"estado\": \"ANULADO\"}"})
    void un_cuerpo_ilegible_o_con_campos_no_admitidos_responde_400(String json) throws Exception {
        UUID ana = UUID.randomUUID();
        UUID victima = UUID.randomUUID();
        UUID salario = categoria(ana, "INGRESO", "Salario");

        MvcResult resultado = registrar(ana, json.replace("AYER", AYER.toString())
                .replace("SAL", salario.toString()).replace("OTRO", victima.toString()));

        assertThat(resultado.getResponse().getStatus()).isEqualTo(400);
        assertThat(resultado.getResponse().getContentType()).startsWith(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        assertThat(movimientosDe(ana)).isZero();
        assertThat(movimientosDe(victima)).isZero();
    }

    // ---------- Consultar ----------

    @Test
    void consulta_un_movimiento_propio_con_sus_lineas() throws Exception {
        UUID ana = UUID.randomUUID();
        UUID mercado = categoria(ana, "GASTO", "Mercado");
        JsonNode creado = cuerpo(registrar(ana, gasto("Éxito", mercado, AYER,
                linea("Arroz", null, "100", null), linea("Leche", null, "50", null))));

        MvcResult resultado = consultar(ana, creado.get("id").asString());

        assertThat(resultado.getResponse().getStatus()).isEqualTo(200);
        assertThat(cuerpo(resultado)).isEqualTo(creado);
    }

    @Test
    void un_movimiento_ajeno_responde_404_igual_que_uno_inexistente_y_queda_intacto() throws Exception {
        UUID ana = UUID.randomUUID();
        UUID luis = UUID.randomUUID();
        String deLuis = idDe(registrar(luis, ingreso(categoria(luis, "INGRESO", "Salario"), "10", AYER)));
        String inexistente = UUID.randomUUID().toString();

        MvcResult consultarAjeno = consultar(ana, deLuis);
        MvcResult consultarInexistente = consultar(ana, inexistente);
        MvcResult eliminarAjeno = eliminar(ana, deLuis);

        assertThat(consultarAjeno.getResponse().getStatus()).isEqualTo(404);
        assertThat(cuerpo(consultarAjeno).get("detail").asString()).isEqualTo("No encontramos ese movimiento.");
        assertThat(sinInstancia(cuerpo(consultarAjeno)).toString()).doesNotContain(deLuis);
        assertThat(sinInstancia(cuerpo(consultarInexistente))).isEqualTo(sinInstancia(cuerpo(consultarAjeno)));
        assertThat(eliminarAjeno.getResponse().getStatus()).isEqualTo(404);
        assertThat(sinInstancia(cuerpo(eliminarAjeno))).isEqualTo(sinInstancia(cuerpo(consultarAjeno)));
        assertThat(fila(deLuis)).containsEntry("usuario_ref", luis);
    }

    @Test
    void un_identificador_que_no_es_uuid_responde_400() throws Exception {
        assertThat(consultar(UUID.randomUUID(), "no-es-un-uuid").getResponse().getStatus()).isEqualTo(400);
    }

    // ---------- Buscar ----------

    @Test
    void busca_solo_lo_propio_del_mas_reciente_al_mas_antiguo_y_por_paginas() throws Exception {
        UUID ana = UUID.randomUUID();
        UUID salario = categoria(ana, "INGRESO", "Salario");
        String antiguo = idDe(registrar(ana, ingreso(salario, "1", AYER.minusDays(2))));
        String medio = idDe(registrar(ana, ingreso(salario, "2", AYER.minusDays(1))));
        String reciente = idDe(registrar(ana, ingreso(salario, "3", AYER)));
        UUID luis = UUID.randomUUID();
        registrar(luis, ingreso(categoria(luis, "INGRESO", "Salario"), "9", AYER));

        JsonNode primera = cuerpo(buscar(ana, "pagina", "0", "tamano", "2"));
        JsonNode segunda = cuerpo(buscar(ana, "pagina", "1", "tamano", "2"));

        assertThat(campos(primera))
                .containsExactlyInAnyOrder("contenido", "pagina", "tamano", "totalElementos", "totalPaginas");
        assertThat(ids(primera.get("contenido"))).containsExactly(reciente, medio);
        assertThat(primera.get("pagina").asInt()).isZero();
        assertThat(primera.get("tamano").asInt()).isEqualTo(2);
        assertThat(primera.get("totalElementos").asLong()).isEqualTo(3);
        assertThat(primera.get("totalPaginas").asInt()).isEqualTo(2);
        assertThat(ids(segunda.get("contenido"))).containsExactly(antiguo);
        assertThat(segunda.get("pagina").asInt()).isEqualTo(1);
    }

    @Test
    void sin_paginacion_devuelve_la_primera_pagina_de_veinte() throws Exception {
        JsonNode pagina = cuerpo(buscar(UUID.randomUUID()));

        assertThat(pagina.get("contenido").isEmpty()).isTrue();
        assertThat(pagina.get("pagina").asInt()).isZero();
        assertThat(pagina.get("tamano").asInt()).isEqualTo(20);
        assertThat(pagina.get("totalElementos").asLong()).isZero();
        assertThat(pagina.get("totalPaginas").asInt()).isZero();
    }

    @Test
    void filtra_por_fechas_tipo_categoria_de_linea_y_comercio() throws Exception {
        UUID ana = UUID.randomUUID();
        UUID salario = categoria(ana, "INGRESO", "Salario");
        UUID mercado = categoria(ana, "GASTO", "Mercado");
        UUID aseo = categoria(ana, "GASTO", "Aseo");
        String sueldo = idDe(registrar(ana, ingreso(salario, "100", AYER.minusDays(5))));
        JsonNode enExito = cuerpo(registrar(ana, gasto("Éxito", mercado, AYER,
                linea("Arroz", null, "10", null), linea("Jabón", null, "5", aseo))));
        String compraExito = enExito.get("id").asString();
        String compraD1 = idDe(registrar(ana, gasto("D1", mercado, AYER.minusDays(1), linea("Pan", null, "3", null))));

        assertThat(ids(cuerpo(buscar(ana, "tipo", "INGRESO")).get("contenido"))).containsExactly(sueldo);
        assertThat(ids(cuerpo(buscar(ana, "desde", AYER.minusDays(1).toString(), "hasta", AYER.toString()))
                .get("contenido"))).containsExactly(compraExito, compraD1);
        assertThat(ids(cuerpo(buscar(ana, "categoriaId", aseo.toString())).get("contenido")))
                .containsExactly(compraExito);
        assertThat(ids(cuerpo(buscar(ana, "comercioId", enExito.get("comercioId").asString())).get("contenido")))
                .containsExactly(compraExito);
    }

    @Test
    void un_rango_de_fechas_al_reves_responde_400_con_su_codigo() throws Exception {
        MvcResult resultado = buscar(UUID.randomUUID(), "desde", AYER.toString(), "hasta", AYER.minusDays(1).toString());

        assertThat(resultado.getResponse().getStatus()).isEqualTo(400);
        assertThat(cuerpo(resultado).get("codigo").asString()).isEqualTo("RANGO_DE_FECHAS_INVALIDO");
    }

    @ParameterizedTest(name = "{0}={1}")
    @CsvSource(delimiter = '|', textBlock = """
            pagina | -1  | pagina: La página empieza en 0
            tamano | 0   | tamano: El tamaño debe estar entre 1 y 100
            tamano | 101 | tamano: El tamaño debe estar entre 1 y 100
            """)
    void una_paginacion_fuera_de_rango_responde_400(String parametro, String valor, String error) throws Exception {
        MvcResult resultado = buscar(UUID.randomUUID(), parametro, valor);

        assertThat(resultado.getResponse().getStatus()).isEqualTo(400);
        assertThat(cuerpo(resultado).get("type").asString()).isEqualTo("/problemas/validacion");
        assertThat(erroresPorCampo(cuerpo(resultado))).containsExactly(error);
    }

    @ParameterizedTest(name = "{0}={1}")
    @CsvSource(delimiter = '|', textBlock = """
            desde       | 05/12/2026
            tipo        | TRASPASO
            categoriaId | no-es-un-uuid
            tamano      | diez
            """)
    void un_filtro_mal_escrito_responde_400(String parametro, String valor) throws Exception {
        MvcResult resultado = buscar(UUID.randomUUID(), parametro, valor);

        assertThat(resultado.getResponse().getStatus()).isEqualTo(400);
        assertThat(resultado.getResponse().getContentType()).startsWith(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
    }

    // ---------- Eliminar ----------

    @Test
    void elimina_el_movimiento_con_sus_lineas_y_responde_204_sin_cuerpo() throws Exception {
        UUID ana = UUID.randomUUID();
        UUID mercado = categoria(ana, "GASTO", "Mercado");
        String id = idDe(registrar(ana, gasto("Éxito", mercado, AYER, linea("Arroz", null, "10", null))));

        MvcResult resultado = eliminar(ana, id);

        assertThat(resultado.getResponse().getStatus()).isEqualTo(204);
        assertThat(texto(resultado)).isEmpty();
        assertThat(movimientosDe(ana)).isZero();
        assertThat(lineasDe(id)).isZero();
        assertThat(comerciosDe(ana)).isEqualTo(1);
        assertThat(eliminar(ana, id).getResponse().getStatus()).isEqualTo(404);
    }

    // ---------- Ayudas ----------

    private int estado(MockHttpServletRequestBuilder peticion) throws Exception {
        return mvc.perform(peticion).andReturn().getResponse().getStatus();
    }

    private MvcResult registrar(UUID usuario, String json) throws Exception {
        return mvc.perform(post(RUTA).with(tokenDe(usuario))
                .contentType(MediaType.APPLICATION_JSON).content(json)).andReturn();
    }

    private MvcResult consultar(UUID usuario, String id) throws Exception {
        return mvc.perform(get(RUTA + "/" + id).with(tokenDe(usuario))).andReturn();
    }

    private MvcResult buscar(UUID usuario, String... parametros) throws Exception {
        MockHttpServletRequestBuilder peticion = get(RUTA).with(tokenDe(usuario));
        for (int i = 0; i < parametros.length; i += 2) {
            peticion.param(parametros[i], parametros[i + 1]);
        }
        return mvc.perform(peticion).andReturn();
    }

    private MvcResult eliminar(UUID usuario, String id) throws Exception {
        return mvc.perform(delete(RUTA + "/" + id).with(tokenDe(usuario))).andReturn();
    }

    private static String ingreso(UUID categoria, String importe, LocalDate fecha) {
        return """
                {"tipo": "INGRESO", "importe": %s, "fecha": "%s", "categoriaId": "%s", "descripcion": "Salario"}
                """.formatted(importe, fecha, categoria);
    }

    private static String gasto(String comercio, UUID categoriaComercio, LocalDate fecha, String... lineas) {
        String categoria = categoriaComercio == null ? "" : ", \"categoriaComercioId\": \"" + categoriaComercio + "\"";
        return """
                {"tipo": "GASTO", "fecha": "%s", "comercio": "%s"%s, "lineas": [%s]}
                """.formatted(fecha, comercio, categoria, String.join(", ", lineas));
    }

    private static String linea(String descripcion, String cantidad, String valorTotal, UUID categoria) {
        StringBuilder json = new StringBuilder("{\"descripcion\": \"").append(descripcion).append('"');
        if (cantidad != null) {
            json.append(", \"cantidad\": ").append(cantidad);
        }
        json.append(", \"valorTotal\": ").append(valorTotal);
        if (categoria != null) {
            json.append(", \"categoriaId\": \"").append(categoria).append('"');
        }
        return json.append('}').toString();
    }

    private UUID categoria(UUID usuario, String tipo, String nombre) {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO categorias (id, usuario_ref, tipo, nombre) VALUES (?, ?, ?, ?)",
                id, usuario, tipo, nombre);
        return id;
    }

    private Map<String, Object> fila(String id) {
        return jdbc.queryForMap("SELECT usuario_ref, importe FROM movimientos WHERE id = ?", UUID.fromString(id));
    }

    private int movimientosDe(UUID usuario) {
        return jdbc.queryForObject("SELECT count(*) FROM movimientos WHERE usuario_ref = ?", Integer.class, usuario);
    }

    private int comerciosDe(UUID usuario) {
        return jdbc.queryForObject("SELECT count(*) FROM comercios WHERE usuario_ref = ?", Integer.class, usuario);
    }

    private int lineasDe(String movimientoId) {
        return jdbc.queryForObject("SELECT count(*) FROM lineas_movimiento WHERE movimiento_id = ?",
                Integer.class, UUID.fromString(movimientoId));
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
