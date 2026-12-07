package com.smartkash.finanzas.metas.adaptadores.web;

import com.smartkash.finanzas.metas.aplicacion.ConsultarMetas;
import com.smartkash.finanzas.metas.aplicacion.CrearMeta;
import com.smartkash.finanzas.metas.aplicacion.RegistrarAporte;
import com.smartkash.finanzas.metas.dominio.SituacionDeMeta;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.List;
import java.util.UUID;

/**
 * Expone las metas de ahorro del usuario autenticado en {@code /api/v1/metas}. El propietario
 * se obtiene siempre del token, nunca del cuerpo ni de la ruta.
 */
@RestController
@RequestMapping(MetasController.RUTA)
class MetasController {

    static final String RUTA = "/api/v1/metas";
    static final String CABECERA_IDEMPOTENCIA = "Idempotency-Key";
    /** Largo de la columna donde se guarda la clave. */
    private static final int LARGO_MAXIMO_DE_LA_CLAVE = 100;

    private final ConsultarMetas consultarMetas;
    private final CrearMeta crearMeta;
    private final RegistrarAporte registrarAporte;

    MetasController(ConsultarMetas consultarMetas, CrearMeta crearMeta, RegistrarAporte registrarAporte) {
        this.consultarMetas = consultarMetas;
        this.crearMeta = crearMeta;
        this.registrarAporte = registrarAporte;
    }

    /** Lista las metas del usuario, de la fecha objetivo más próxima a la más lejana. */
    @GetMapping
    List<MetaRespuesta> listar(@AuthenticationPrincipal Jwt token) {
        return consultarMetas.consultar(duenoDe(token)).stream().map(MetaRespuesta::de).toList();
    }

    /** Crea una meta y responde 201 con su ubicación. */
    @PostMapping
    ResponseEntity<MetaRespuesta> crear(@AuthenticationPrincipal Jwt token,
                                        @Valid @RequestBody CrearMetaSolicitud solicitud) {
        SituacionDeMeta creada = crearMeta.crear(
                duenoDe(token), solicitud.nombre(), solicitud.objetivo(), solicitud.fechaObjetivo());
        return ResponseEntity.created(URI.create(RUTA + "/" + creada.id())).body(MetaRespuesta.de(creada));
    }

    /**
     * Registra un aporte o un retiro y responde 201 con la meta recalculada. Con la cabecera
     * {@code Idempotency-Key}, un reintento recibe la misma respuesta sin registrar dos veces.
     */
    @PostMapping("/{id}/aportes")
    ResponseEntity<MetaRespuesta> aportar(@AuthenticationPrincipal Jwt token,
                                          @PathVariable UUID id,
                                          @RequestHeader(name = CABECERA_IDEMPOTENCIA, required = false) String clave,
                                          @Valid @RequestBody AporteSolicitud solicitud) {
        validarClave(clave);
        SituacionDeMeta meta = registrarAporte.registrar(duenoDe(token), id, solicitud.comoAporte(), clave);
        return ResponseEntity.status(HttpStatus.CREATED).body(MetaRespuesta.de(meta));
    }

    private static void validarClave(String clave) {
        if (clave == null) {
            return;
        }
        if (clave.isBlank()) {
            throw new ClaveDeIdempotenciaInvalida("La clave de idempotencia no puede estar vacía");
        }
        if (clave.length() > LARGO_MAXIMO_DE_LA_CLAVE) {
            throw new ClaveDeIdempotenciaInvalida(
                    "La clave de idempotencia admite como máximo " + LARGO_MAXIMO_DE_LA_CLAVE + " caracteres");
        }
    }

    private static UUID duenoDe(Jwt token) {
        return UUID.fromString(token.getSubject());
    }
}
