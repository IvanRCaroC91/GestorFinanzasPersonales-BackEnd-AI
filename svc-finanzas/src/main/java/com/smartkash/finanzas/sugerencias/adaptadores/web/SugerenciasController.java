package com.smartkash.finanzas.sugerencias.adaptadores.web;

import com.smartkash.finanzas.sugerencias.aplicacion.SugerirCategorias;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * Expone la sugerencia de categoría en {@code /api/v1/movimientos/sugerencia} (un movimiento) y
 * {@code /api/v1/movimientos/sugerencias} (lote). Ninguna de las dos modifica datos: el usuario
 * decide después si acepta la categoría propuesta.
 *
 * <p>El propietario se obtiene siempre del token. Sin regla, sin consentimiento, sin cuota o si el
 * proveedor falla, la respuesta es 200 con origen {@code NINGUNA}.</p>
 */
@RestController
@RequestMapping(SugerenciasController.RUTA)
class SugerenciasController {

    static final String RUTA = "/api/v1/movimientos";

    private final SugerirCategorias sugerirCategorias;

    SugerenciasController(SugerirCategorias sugerirCategorias) {
        this.sugerirCategorias = sugerirCategorias;
    }

    /** Sugiere la categoría de un movimiento a partir de los parámetros de la URL. */
    @GetMapping("/sugerencia")
    SugerenciaRespuesta sugerir(@AuthenticationPrincipal Jwt token, @Valid ParametrosDeSugerencia parametros) {
        return SugerenciaRespuesta.de(sugerirCategorias.sugerir(duenoDe(token), parametros.comoConsulta()));
    }

    /** Sugiere la categoría de hasta 50 elementos y responde un resultado por elemento, en el mismo orden. */
    @PostMapping("/sugerencias")
    SugerenciasLoteRespuesta sugerirEnLote(@AuthenticationPrincipal Jwt token,
                                           @Valid @RequestBody SugerenciasLoteSolicitud solicitud) {
        return SugerenciasLoteRespuesta.de(sugerirCategorias.sugerirEnLote(duenoDe(token),
                solicitud.elementos().stream().map(ElementoSugerenciaSolicitud::comoElemento).toList()));
    }

    private static UUID duenoDe(Jwt token) {
        return UUID.fromString(token.getSubject());
    }
}
