package com.smartkash.finanzas.asistente.adaptadores.web;

import com.smartkash.finanzas.asistente.dominio.ConsentimientoIaRequerido;
import com.smartkash.nucleo.web.errores.Problemas;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.net.URI;

/**
 * Traduce las excepciones del asistente a respuestas RFC 9457: sin consentimiento de IA responde
 * 403 de tipo {@code /problemas/prohibido} con el código {@code CONSENTIMIENTO_IA_REQUERIDO}.
 */
@RestControllerAdvice
@Order(Ordered.LOWEST_PRECEDENCE - 1)
class ManejadorErroresDelAsistente {

    private static final URI TIPO_PROHIBIDO = URI.create("/problemas/prohibido");
    private static final String CODIGO_CONSENTIMIENTO = "CONSENTIMIENTO_IA_REQUERIDO";

    @ExceptionHandler(ConsentimientoIaRequerido.class)
    ResponseEntity<ProblemDetail> sinConsentimiento(ConsentimientoIaRequerido error) {
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, error.getMessage());
        problema.setType(TIPO_PROHIBIDO);
        problema.setTitle("No tiene permiso");
        problema.setProperty(Problemas.CODIGO, CODIGO_CONSENTIMIENTO);
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(problema);
    }
}
