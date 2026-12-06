package com.smartkash.finanzas.movimientos.adaptadores.web;

import com.smartkash.finanzas.movimientos.aplicacion.CambiarCategoriaDeComercio;
import com.smartkash.finanzas.movimientos.aplicacion.ConsultarComercios;
import com.smartkash.finanzas.movimientos.aplicacion.ConsultarComerciosDelMes;
import com.smartkash.finanzas.movimientos.dominio.Comercio;
import com.smartkash.nucleo.web.errores.ErrorCampo;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.YearMonth;
import java.util.List;
import java.util.UUID;

/**
 * Expone los comercios del usuario autenticado en {@code /api/v1/comercios}. Los comercios se
 * crean al registrar el primer gasto en ellos; aquí solo se listan y se cambia su categoría.
 */
@RestController
@RequestMapping(ComerciosController.RUTA)
class ComerciosController {

    static final String RUTA = "/api/v1/comercios";

    private final ConsultarComercios consultarComercios;
    private final ConsultarComerciosDelMes consultarComerciosDelMes;
    private final CambiarCategoriaDeComercio cambiarCategoria;

    ComerciosController(ConsultarComercios consultarComercios, ConsultarComerciosDelMes consultarComerciosDelMes,
                        CambiarCategoriaDeComercio cambiarCategoria) {
        this.consultarComercios = consultarComercios;
        this.consultarComerciosDelMes = consultarComerciosDelMes;
        this.cambiarCategoria = cambiarCategoria;
    }

    /**
     * Lista los comercios del usuario ordenados por nombre, filtrados por texto si se envía. Con
     * {@code mes} ({@code AAAA-MM}), cada comercio lleva su gasto y su número de compras de ese mes.
     */
    @GetMapping
    List<ComercioRespuesta> listar(@AuthenticationPrincipal Jwt token,
                                   @RequestParam(required = false) String texto,
                                   @RequestParam(required = false) YearMonth mes) {
        if (texto != null && texto.length() > Comercio.LARGO_MAXIMO_DEL_NOMBRE) {
            throw new SolicitudInvalida(List.of(new ErrorCampo("texto",
                    "El texto admite como máximo " + Comercio.LARGO_MAXIMO_DEL_NOMBRE + " caracteres")));
        }
        if (mes != null) {
            return consultarComerciosDelMes.consultar(duenoDe(token), texto, mes).stream()
                    .map(ComercioRespuesta::de)
                    .toList();
        }
        return consultarComercios.consultar(duenoDe(token), texto).stream()
                .map(ComercioRespuesta::de)
                .toList();
    }

    /**
     * Cambia la categoría por defecto comprobando la versión recibida. Los gastos ya
     * registrados conservan la categoría de sus líneas.
     */
    @PatchMapping("/{id}")
    ComercioRespuesta cambiarCategoria(@AuthenticationPrincipal Jwt token,
                                       @PathVariable UUID id,
                                       @Valid @RequestBody CambiarCategoriaDeComercioSolicitud solicitud) {
        return ComercioRespuesta.de(
                cambiarCategoria.cambiar(duenoDe(token), id, solicitud.categoriaId(), solicitud.version()));
    }

    private static UUID duenoDe(Jwt token) {
        return UUID.fromString(token.getSubject());
    }
}
