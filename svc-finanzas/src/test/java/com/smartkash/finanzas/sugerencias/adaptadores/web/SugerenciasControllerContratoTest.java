package com.smartkash.finanzas.sugerencias.adaptadores.web;

import com.smartkash.finanzas.PruebaConContenedores;
import com.smartkash.finanzas.sugerencias.aplicacion.SugerirCategorias;
import com.smartkash.finanzas.sugerencias.dominio.ConsultaDeSugerencia;
import com.smartkash.finanzas.sugerencias.dominio.ElementoAClasificar;
import com.smartkash.finanzas.sugerencias.dominio.MotivoDeSugerencia;
import com.smartkash.finanzas.sugerencias.dominio.Sugerencia;
import com.smartkash.finanzas.sugerencias.dominio.SugerenciaDeElemento;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

@SpringBootTest(properties = {
        "finanzas.asistente.url=http://localhost:1",
        "finanzas.asistente.tiempo-conexion=1s",
        "finanzas.asistente.tiempo-lectura=5s"})
class SugerenciasControllerContratoTest extends PruebaConContenedores {

    private static final UUID USUARIO = UUID.randomUUID();
    private static final String RUTA = "/api/v1/movimientos";

    @Autowired
    private WebApplicationContext contexto;

    private MockMvc mvc;

    @MockitoBean
    private SugerirCategorias sugerirCategorias;

    @org.junit.jupiter.api.BeforeEach
    void prepararMockMvc() {
        mvc = MockMvcBuilders.webAppContextSetup(contexto).apply(springSecurity()).build();
    }

    @Test
    void get_mantiene_la_ruta_y_el_contrato_de_respuesta_publico() throws Exception {
        when(sugerirCategorias.sugerir(eq(USUARIO), any(ConsultaDeSugerencia.class)))
                .thenReturn(Sugerencia.ninguna(MotivoDeSugerencia.FALLO_DEL_PROVEEDOR));

        var resultado = mvc.perform(get(RUTA + "/sugerencia")
                .with(jwt().jwt(token -> token.subject(USUARIO.toString())))
                .param("descripcion", "Compra")
                .param("importe", "20000.00")
                .param("tipo", "GASTO"))
                .andReturn();

        assertThat(resultado.getResponse().getStatus()).isEqualTo(200);
        assertThat(resultado.getResponse().getContentAsString())
                .isEqualTo("{\"categoriaId\":null,\"origen\":\"NINGUNA\",\"confianza\":null}");
        verify(sugerirCategorias).sugerir(eq(USUARIO), any(ConsultaDeSugerencia.class));
    }

    @Test
    void post_mantiene_el_contrato_del_lote_y_el_orden_de_resultados() throws Exception {
        when(sugerirCategorias.sugerirEnLote(eq(USUARIO), any()))
                .thenReturn(List.of(new SugerenciaDeElemento("fila-1", Sugerencia.ninguna(
                                MotivoDeSugerencia.FALLO_DEL_PROVEEDOR)),
                        new SugerenciaDeElemento("fila-2", Sugerencia.porIa(UUID.randomUUID(),
                                new java.math.BigDecimal("0.83")))));
        String solicitud = """
                {"elementos":[
                  {"clave":"fila-1","descripcion":"Compra A","importe":1000,"tipo":"GASTO"},
                  {"clave":"fila-2","descripcion":"Compra B","importe":2000,"tipo":"GASTO"}]}
                """;

        var resultado = mvc.perform(post(RUTA + "/sugerencias")
                .with(jwt().jwt(token -> token.subject(USUARIO.toString())))
                .contentType(MediaType.APPLICATION_JSON)
                .content(solicitud))
                .andReturn();

        assertThat(resultado.getResponse().getStatus()).isEqualTo(200);
        String cuerpo = resultado.getResponse().getContentAsString();
        assertThat(cuerpo).contains("\"resultados\":[", "\"clave\":\"fila-1\"", "\"clave\":\"fila-2\"",
                "\"origen\":\"NINGUNA\"", "\"origen\":\"IA\"", "\"confianza\":0.83");
        assertThat(cuerpo.indexOf("fila-1")).isLessThan(cuerpo.indexOf("fila-2"));
        verify(sugerirCategorias).sugerirEnLote(eq(USUARIO), any());
    }

    @Test
    void las_rutas_publicas_exigen_un_token() throws Exception {
        var resultado = mvc.perform(get(RUTA + "/sugerencia")
                .param("descripcion", "Compra")
                .param("importe", "20000")
                .param("tipo", "GASTO"))
                .andReturn();

        assertThat(resultado.getResponse().getStatus()).isEqualTo(401);
    }
}
