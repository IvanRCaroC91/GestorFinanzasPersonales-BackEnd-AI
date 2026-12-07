package com.smartkash.finanzas.presupuestos.adaptadores.web;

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
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * Pruebas HTTP de la copia de presupuestos entre meses contra PostgreSQL real: crea los que
 * faltan, omite los que ya existen sin sobrescribirlos y no toca los de otros usuarios.
 */
@SpringBootTest
class CopiaDePresupuestosControllerTest extends PruebaConContenedores {

    private static final String RUTA = "/api/v1/presupuestos/copia";
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final YearMonth OCTUBRE = YearMonth.of(2026, 10);
    private static final YearMonth NOVIEMBRE = YearMonth.of(2026, 11);

    @Autowired
    private WebApplicationContext contexto;

    @Autowired
    private JdbcTemplate jdbc;

    private MockMvc mvc;

    private final UUID ana = UUID.randomUUID();
    private final UUID luis = UUID.randomUUID();
    private final List<UUID> categoriasDeAna = new ArrayList<>();

    /** Ana tiene cinco presupuestos en octubre; en noviembre ya tiene el de la primera categoría. */
    @BeforeEach
    void preparar() {
        mvc = MockMvcBuilders.webAppContextSetup(contexto).apply(springSecurity()).build();
        for (int i = 1; i <= 5; i++) {
            UUID categoria = categoria(ana, "Gasto " + i);
            categoriasDeAna.add(categoria);
            presupuesto(ana, categoria, OCTUBRE, String.valueOf(i * 100_000));
        }
        presupuesto(ana, categoriasDeAna.getFirst(), NOVIEMBRE, "999");
        presupuesto(luis, categoria(luis, "Mercado"), OCTUBRE, "500");
    }

    @Test
    void sin_token_responde_401() throws Exception {
        assertThat(mvc.perform(post(RUTA).contentType(MediaType.APPLICATION_JSON).content(cuerpo(OCTUBRE, NOVIEMBRE)))
                .andReturn().getResponse().getStatus()).isEqualTo(401);
    }

    @Test
    void con_cinco_en_octubre_y_uno_ya_en_noviembre_crea_cuatro_y_omite_uno() throws Exception {
        MvcResult resultado = copiar(ana, cuerpo(OCTUBRE, NOVIEMBRE));

        assertThat(resultado.getResponse().getStatus()).isEqualTo(200);
        JsonNode respuesta = leer(resultado);
        assertThat(respuesta.get("creados").asInt()).isEqualTo(4);
        assertThat(respuesta.get("omitidos").asInt()).isEqualTo(1);
        assertThat(campos(respuesta)).containsExactlyInAnyOrder("creados", "omitidos");
        assertThat(presupuestosDe(ana, NOVIEMBRE)).isEqualTo(5);
    }

    @Test
    void no_sobrescribe_el_que_ya_existia_y_copia_los_limites_del_origen() throws Exception {
        copiar(ana, cuerpo(OCTUBRE, NOVIEMBRE));

        assertThat(limite(ana, categoriasDeAna.getFirst(), NOVIEMBRE)).isEqualByComparingTo("999");
        assertThat(limite(ana, categoriasDeAna.get(2), NOVIEMBRE)).isEqualByComparingTo("300000");
    }

    @Test
    void repetir_la_copia_no_crea_nada_y_omite_todo() throws Exception {
        copiar(ana, cuerpo(OCTUBRE, NOVIEMBRE));

        JsonNode segunda = leer(copiar(ana, cuerpo(OCTUBRE, NOVIEMBRE)));

        assertThat(segunda.get("creados").asInt()).isZero();
        assertThat(segunda.get("omitidos").asInt()).isEqualTo(5);
    }

    @Test
    void un_mes_de_origen_sin_presupuestos_no_crea_ni_omite_nada() throws Exception {
        JsonNode respuesta = leer(copiar(ana, cuerpo(YearMonth.of(2025, 1), NOVIEMBRE)));

        assertThat(respuesta.get("creados").asInt()).isZero();
        assertThat(respuesta.get("omitidos").asInt()).isZero();
    }

    @Test
    void solo_copia_los_presupuestos_del_usuario_del_token() throws Exception {
        copiar(ana, cuerpo(OCTUBRE, NOVIEMBRE));

        assertThat(presupuestosDe(luis, NOVIEMBRE)).isZero();
        assertThat(leer(copiar(luis, cuerpo(OCTUBRE, NOVIEMBRE))).get("creados").asInt()).isEqualTo(1);
        assertThat(presupuestosDe(ana, NOVIEMBRE)).isEqualTo(5);
    }

    @Test
    void copiar_un_mes_sobre_si_mismo_responde_400_con_su_codigo() throws Exception {
        MvcResult resultado = copiar(ana, cuerpo(OCTUBRE, OCTUBRE));

        assertThat(resultado.getResponse().getStatus()).isEqualTo(400);
        assertThat(leer(resultado).get("codigo").asString()).isEqualTo("MESES_DE_COPIA_IGUALES");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{\"mesOrigen\":\"2026-10\"}",
            "{\"mesDestino\":\"2026-11\"}",
            "{\"mesOrigen\":\"2026-13\",\"mesDestino\":\"2026-11\"}",
            "{\"mesOrigen\":\"2026-10\",\"mesDestino\":\"2026-11\",\"sobrescribir\":true}"
    })
    void datos_invalidos_responden_400_sin_copiar(String json) throws Exception {
        assertThat(copiar(ana, json).getResponse().getStatus()).isEqualTo(400);
        assertThat(presupuestosDe(ana, NOVIEMBRE)).isEqualTo(1);
    }

    private MvcResult copiar(UUID usuario, String json) throws Exception {
        return mvc.perform(post(RUTA).with(jwt().jwt(t -> t.subject(usuario.toString())))
                .contentType(MediaType.APPLICATION_JSON).content(json)).andReturn();
    }

    private static String cuerpo(YearMonth origen, YearMonth destino) {
        return "{\"mesOrigen\":\"%s\",\"mesDestino\":\"%s\"}".formatted(origen, destino);
    }

    private static JsonNode leer(MvcResult resultado) throws Exception {
        return JSON.readTree(resultado.getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    private static List<String> campos(JsonNode nodo) {
        List<String> nombres = new ArrayList<>();
        nodo.propertyNames().forEach(nombres::add);
        return nombres;
    }

    private int presupuestosDe(UUID usuario, YearMonth mes) {
        Integer total = jdbc.queryForObject("SELECT count(*) FROM presupuestos WHERE usuario_ref = ? AND mes = ?",
                Integer.class, usuario, mes.atDay(1));
        return total == null ? 0 : total;
    }

    private BigDecimal limite(UUID usuario, UUID categoria, YearMonth mes) {
        return jdbc.queryForObject(
                "SELECT limite FROM presupuestos WHERE usuario_ref = ? AND categoria_id = ? AND mes = ?",
                BigDecimal.class, usuario, categoria, mes.atDay(1));
    }

    private UUID categoria(UUID usuario, String nombre) {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO categorias (id, usuario_ref, tipo, nombre) VALUES (?, ?, 'GASTO', ?)",
                id, usuario, nombre);
        return id;
    }

    private void presupuesto(UUID usuario, UUID categoria, YearMonth mes, String limite) {
        LocalDate primerDia = mes.atDay(1);
        jdbc.update("INSERT INTO presupuestos (id, usuario_ref, categoria_id, mes, limite) VALUES (?, ?, ?, ?, ?)",
                UUID.randomUUID(), usuario, categoria, primerDia, new BigDecimal(limite));
    }
}
