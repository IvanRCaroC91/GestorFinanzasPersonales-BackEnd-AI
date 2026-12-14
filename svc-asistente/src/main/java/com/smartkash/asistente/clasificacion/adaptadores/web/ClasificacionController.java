package com.smartkash.asistente.clasificacion.adaptadores.web;

import com.smartkash.asistente.clasificacion.aplicacion.ClasificarMovimiento;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * Expone la clasificación interna con IA en {@code POST /interno/clasificar}. Exige el token del
 * usuario; el propietario sale siempre del token y, sin consentimiento, sin cuota o si falla el
 * proveedor, responde 200 con origen {@code NINGUNA}.
 */
@RestController
class ClasificacionController {

    static final String RUTA = "/interno/clasificar";

    private final ClasificarMovimiento clasificarMovimiento;

    ClasificacionController(ClasificarMovimiento clasificarMovimiento) {
        this.clasificarMovimiento = clasificarMovimiento;
    }

    /** Clasifica el movimiento entre las categorías recibidas y responde 200. */
    @PostMapping(RUTA)
    ClasificacionRespuesta clasificar(@AuthenticationPrincipal Jwt token,
                                      @Valid @RequestBody ClasificacionSolicitud solicitud) {
        return ClasificacionRespuesta.de(clasificarMovimiento.clasificar(
                UUID.fromString(token.getSubject()), solicitud.comoConsulta()));
    }
}
