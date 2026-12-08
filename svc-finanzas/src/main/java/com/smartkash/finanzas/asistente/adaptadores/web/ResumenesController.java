package com.smartkash.finanzas.asistente.adaptadores.web;

import com.smartkash.finanzas.asistente.aplicacion.GenerarResumenDelMes;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * Expone el resumen del mes en {@code /api/v1/asistente/resumenes}. El resumen no se guarda: cada
 * petición lo genera de nuevo. El propietario se obtiene siempre del token.
 */
@RestController
class ResumenesController {

    static final String RUTA = "/api/v1/asistente/resumenes";

    private final GenerarResumenDelMes generarResumen;

    ResumenesController(GenerarResumenDelMes generarResumen) {
        this.generarResumen = generarResumen;
    }

    /** Genera el resumen del mes pedido y responde 201; sin consentimiento de IA responde 403. */
    @PostMapping(RUTA)
    @ResponseStatus(HttpStatus.CREATED)
    ResumenRespuesta generar(@AuthenticationPrincipal Jwt token, @Valid @RequestBody ResumenSolicitud solicitud) {
        return ResumenRespuesta.de(generarResumen.generar(UUID.fromString(token.getSubject()), solicitud.mes()));
    }
}
