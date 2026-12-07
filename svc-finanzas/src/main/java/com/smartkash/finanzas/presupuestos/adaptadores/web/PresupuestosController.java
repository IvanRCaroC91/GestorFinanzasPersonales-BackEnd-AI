package com.smartkash.finanzas.presupuestos.adaptadores.web;

import com.smartkash.finanzas.presupuestos.aplicacion.CambiarLimite;
import com.smartkash.finanzas.presupuestos.aplicacion.ConsultarPresupuestos;
import com.smartkash.finanzas.presupuestos.aplicacion.CopiarPresupuestos;
import com.smartkash.finanzas.presupuestos.aplicacion.CrearPresupuesto;
import com.smartkash.finanzas.presupuestos.aplicacion.EliminarPresupuesto;
import com.smartkash.finanzas.presupuestos.dominio.Presupuesto;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;

/**
 * Expone los presupuestos del usuario autenticado en {@code /api/v1/presupuestos}.
 * El propietario se obtiene siempre del token, nunca del cuerpo ni de la ruta.
 */
@RestController
@RequestMapping(PresupuestosController.RUTA)
class PresupuestosController {

    static final String RUTA = "/api/v1/presupuestos";

    private final ConsultarPresupuestos consultarPresupuestos;
    private final CrearPresupuesto crearPresupuesto;
    private final CambiarLimite cambiarLimite;
    private final EliminarPresupuesto eliminarPresupuesto;
    private final CopiarPresupuestos copiarPresupuestos;

    PresupuestosController(ConsultarPresupuestos consultarPresupuestos, CrearPresupuesto crearPresupuesto,
                           CambiarLimite cambiarLimite, EliminarPresupuesto eliminarPresupuesto,
                           CopiarPresupuestos copiarPresupuestos) {
        this.consultarPresupuestos = consultarPresupuestos;
        this.crearPresupuesto = crearPresupuesto;
        this.cambiarLimite = cambiarLimite;
        this.eliminarPresupuesto = eliminarPresupuesto;
        this.copiarPresupuestos = copiarPresupuestos;
    }

    /**
     * Copia los presupuestos de un mes a otro y responde 200 con cuántos creó y cuántos omitió
     * porque ya existían. No sobrescribe ninguno.
     */
    @PostMapping("/copia")
    ResultadoCopiaRespuesta copiar(@AuthenticationPrincipal Jwt token,
                                   @Valid @RequestBody CopiaDePresupuestosSolicitud solicitud) {
        return ResultadoCopiaRespuesta.de(copiarPresupuestos.copiar(duenoDe(token), solicitud.comoCopia()));
    }

    /** Lista los presupuestos del usuario en el mes indicado. */
    @GetMapping
    List<PresupuestoRespuesta> listar(@AuthenticationPrincipal Jwt token,
                                      @RequestParam YearMonth mes) {
        return consultarPresupuestos.consultar(duenoDe(token), mes).stream()
                .map(PresupuestoRespuesta::de)
                .toList();
    }

    /** Define un presupuesto y responde 201 con su ubicación. */
    @PostMapping
    ResponseEntity<PresupuestoRespuesta> crear(@AuthenticationPrincipal Jwt token,
                                               @Valid @RequestBody CrearPresupuestoSolicitud solicitud) {
        Presupuesto creado = crearPresupuesto.crear(
                duenoDe(token), solicitud.categoriaId(), solicitud.mes(), solicitud.limite());
        return ResponseEntity.created(URI.create(RUTA + "/" + creado.id()))
                .body(PresupuestoRespuesta.de(creado));
    }

    /** Cambia el límite comprobando la versión recibida. */
    @PatchMapping("/{id}")
    PresupuestoRespuesta cambiarLimite(@AuthenticationPrincipal Jwt token,
                                       @PathVariable UUID id,
                                       @Valid @RequestBody CambiarLimiteSolicitud solicitud) {
        return PresupuestoRespuesta.de(
                cambiarLimite.cambiar(duenoDe(token), id, solicitud.limite(), solicitud.version()));
    }

    /** Elimina el presupuesto y responde 204. */
    @DeleteMapping("/{id}")
    ResponseEntity<Void> eliminar(@AuthenticationPrincipal Jwt token, @PathVariable UUID id) {
        eliminarPresupuesto.eliminar(duenoDe(token), id);
        return ResponseEntity.noContent().build();
    }

    private static UUID duenoDe(Jwt token) {
        return UUID.fromString(token.getSubject());
    }
}
