package com.smartkash.asistente.clasificacion.adaptadores.web;

import com.smartkash.asistente.clasificacion.aplicacion.ClasificarMovimiento;
import com.smartkash.asistente.clasificacion.dominio.CategoriaCandidata;
import com.smartkash.asistente.clasificacion.dominio.ConsultaDeClasificacion;
import com.smartkash.asistente.clasificacion.dominio.OrigenDeClasificacion;
import com.smartkash.asistente.clasificacion.dominio.ResultadoDeClasificacion;
import com.smartkash.asistente.clasificacion.dominio.TipoDeMovimiento;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ClasificacionControllerTest {

    @Test
    void usa_el_propietario_del_token_y_mapea_la_respuesta_interna() {
        UUID usuario = UUID.randomUUID();
        UUID categoria = UUID.randomUUID();
        ClasificarMovimiento caso = mock(ClasificarMovimiento.class);
        ClasificacionController controlador = new ClasificacionController(caso);
        ClasificacionSolicitud solicitud = new ClasificacionSolicitud("Compra", "Tienda",
                new BigDecimal("20000.00"), TipoDeMovimiento.GASTO,
                List.of(new ClasificacionSolicitud.CategoriaSolicitud(categoria, "Mercado")));
        Jwt token = Jwt.withTokenValue("token-test")
                .header("alg", "none")
                .subject(usuario.toString())
                .build();
        when(caso.clasificar(eq(usuario), org.mockito.ArgumentMatchers.any(ConsultaDeClasificacion.class)))
                .thenReturn(ResultadoDeClasificacion.porIa(categoria, new BigDecimal("0.83")));

        ClasificacionRespuesta respuesta = controlador.clasificar(token, solicitud);

        verify(caso).clasificar(eq(usuario), org.mockito.ArgumentMatchers.any(ConsultaDeClasificacion.class));
        assertThat(respuesta.categoriaId()).isEqualTo(categoria);
        assertThat(respuesta.origen()).isEqualTo(OrigenDeClasificacion.IA);
        assertThat(respuesta.confianza()).isEqualByComparingTo("0.83");
    }
}
