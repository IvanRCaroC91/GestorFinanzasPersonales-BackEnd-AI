package com.smartkash.finanzas.categorias.adaptadores.web;

import com.smartkash.finanzas.PruebaConContenedores;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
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
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

/**
 * Pruebas HTTP de la eliminación de categorías contra PostgreSQL real: solo se elimina una
 * categoría sin uso; si la usan movimientos, líneas, comercios o presupuestos, responde 409.
 */
@SpringBootTest
class EliminarCategoriaControllerTest extends PruebaConContenedores {

    private static final String RUTA = "/api/v1/categorias";
    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Autowired
    private WebApplicationContext contexto;

    @Autowired
    private JdbcTemplate jdbc;

    private MockMvc mvc;

    private final UUID ana = UUID.randomUUID();

    @BeforeEach
    void preparar() {
        mvc = MockMvcBuilders.webAppContextSetup(contexto).apply(springSecurity()).build();
    }

    @Test
    void sin_token_responde_401() throws Exception {
        assertThat(mvc.perform(delete(RUTA + "/" + UUID.randomUUID())).andReturn().getResponse().getStatus())
                .isEqualTo(401);
    }

    @Test
    void una_categoria_sin_uso_se_elimina_con_204_y_deja_de_listarse() throws Exception {
        UUID viajes = categoria(ana, "GASTO", "Viajes");

        assertThat(eliminar(ana, viajes).getResponse().getStatus()).isEqualTo(204);
        assertThat(existe(viajes)).isFalse();
        String lista = mvc.perform(get(RUTA).with(jwt().jwt(t -> t.subject(ana.toString()))))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(lista).doesNotContain(viajes.toString());
    }

    @Test
    void una_categoria_sembrada_por_defecto_sin_uso_tambien_se_elimina() throws Exception {
        mvc.perform(get(RUTA).with(jwt().jwt(t -> t.subject(ana.toString()))));
        UUID mascotas = jdbc.queryForObject(
                "SELECT id FROM categorias WHERE usuario_ref = ? AND nombre = 'Mascotas'", UUID.class, ana);

        assertThat(eliminar(ana, mascotas).getResponse().getStatus()).isEqualTo(204);
        assertThat(existe(mascotas)).isFalse();
    }

    @Test
    void una_categoria_usada_por_un_ingreso_responde_409_y_no_se_elimina() throws Exception {
        UUID salario = categoria(ana, "INGRESO", "Salario");
        movimiento(ana, "INGRESO", salario, null, "EFECTIVO");

        comprobarEnUso(salario);
    }

    @Test
    void una_categoria_usada_solo_por_un_movimiento_anulado_tambien_esta_en_uso() throws Exception {
        UUID salario = categoria(ana, "INGRESO", "Salario");
        movimiento(ana, "INGRESO", salario, null, "ANULADO");

        comprobarEnUso(salario);
    }

    @Test
    void una_categoria_usada_por_una_linea_de_gasto_responde_409() throws Exception {
        UUID mercado = categoria(ana, "GASTO", "Mercado");
        UUID aseo = categoria(ana, "GASTO", "Aseo");
        UUID gasto = movimiento(ana, "GASTO", null, comercio(ana, "Éxito", mercado), "EFECTIVO");
        jdbc.update("""
                INSERT INTO lineas_movimiento (id, usuario_ref, movimiento_id, numero, descripcion, valor_total, categoria_id)
                VALUES (?, ?, ?, 1, 'Jabón', 10, ?)
                """, UUID.randomUUID(), ana, gasto, aseo);

        comprobarEnUso(aseo);
    }

    @Test
    void una_categoria_usada_por_un_comercio_responde_409() throws Exception {
        UUID cafeteria = categoria(ana, "GASTO", "Cafetería");
        comercio(ana, "Juan Valdez", cafeteria);

        comprobarEnUso(cafeteria);
    }

    @Test
    void una_categoria_usada_por_un_presupuesto_responde_409() throws Exception {
        UUID ropa = categoria(ana, "GASTO", "Ropa");
        jdbc.update("INSERT INTO presupuestos (id, usuario_ref, categoria_id, mes, limite) VALUES (?, ?, ?, ?, 100)",
                UUID.randomUUID(), ana, ropa, LocalDate.of(2026, 12, 1));

        comprobarEnUso(ropa);
    }

    @Test
    void una_categoria_ajena_o_inexistente_responde_404_sin_tocarla() throws Exception {
        UUID deLuis = categoria(UUID.randomUUID(), "GASTO", "Viajes");

        assertThat(eliminar(ana, deLuis).getResponse().getStatus()).isEqualTo(404);
        assertThat(eliminar(ana, UUID.randomUUID()).getResponse().getStatus()).isEqualTo(404);
        assertThat(existe(deLuis)).isTrue();
    }

    private void comprobarEnUso(UUID categoria) throws Exception {
        MvcResult resultado = eliminar(ana, categoria);

        assertThat(resultado.getResponse().getStatus()).isEqualTo(409);
        JsonNode problema = JSON.readTree(resultado.getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertThat(problema.get("codigo").asString()).isEqualTo("CATEGORIA_EN_USO");
        assertThat(existe(categoria)).isTrue();
    }

    private MvcResult eliminar(UUID usuario, UUID categoria) throws Exception {
        return mvc.perform(delete(RUTA + "/" + categoria).with(jwt().jwt(t -> t.subject(usuario.toString()))))
                .andReturn();
    }

    private boolean existe(UUID categoria) {
        Integer total = jdbc.queryForObject("SELECT count(*) FROM categorias WHERE id = ?", Integer.class, categoria);
        return total != null && total == 1;
    }

    private UUID categoria(UUID usuario, String tipo, String nombre) {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO categorias (id, usuario_ref, tipo, nombre) VALUES (?, ?, ?, ?)", id, usuario, tipo, nombre);
        return id;
    }

    private UUID comercio(UUID usuario, String nombre, UUID categoria) {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO comercios (id, usuario_ref, nombre, categoria_id) VALUES (?, ?, ?, ?)",
                id, usuario, nombre, categoria);
        return id;
    }

    private UUID movimiento(UUID usuario, String tipo, UUID categoria, UUID comercio, String estado) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO movimientos (id, usuario_ref, tipo, categoria_id, comercio_id, importe, fecha, descripcion,
                                         estado, motivo_anulacion)
                VALUES (?, ?, ?, ?, ?, ?, ?, 'Prueba', ?, ?)
                """, id, usuario, tipo, categoria, comercio, new BigDecimal("10"), LocalDate.of(2026, 12, 1), estado,
                "ANULADO".equals(estado) ? "Error" : null);
        return id;
    }
}
