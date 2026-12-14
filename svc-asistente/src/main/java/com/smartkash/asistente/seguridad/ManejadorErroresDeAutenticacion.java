package com.smartkash.asistente.seguridad;

import com.smartkash.nucleo.web.errores.Problemas;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Convierte los fallos de autenticación en un {@code 401} con el formato RFC 9457 (estándar
 * público para describir errores de una API web).
 *
 * <p>La respuesta es idéntica sea cual sea el motivo, que solo se escribe en el log, a nivel de
 * depuración y sin el token. Tiene prioridad sobre el manejador común, que respondería
 * {@code 500}.</p>
 */
@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
class ManejadorErroresDeAutenticacion {

    private static final Logger LOG = LoggerFactory.getLogger(ManejadorErroresDeAutenticacion.class);

    private static final String DETALLE = "Se requiere un token de acceso válido.";

    /**
     * Responde {@code 401} con el error estándar.
     *
     * @param error el motivo del rechazo; solo se usa para el log
     * @return la respuesta, igual para cualquier motivo
     */
    @ExceptionHandler(AuthenticationException.class)
    ResponseEntity<ProblemDetail> noAutenticado(AuthenticationException error) {
        LOG.debug("Petición rechazada por falta de autenticación válida: {}",
                error.getClass().getSimpleName());
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .header(HttpHeaders.WWW_AUTHENTICATE, "Bearer")
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(Problemas.noAutenticado(DETALLE));
    }
}
