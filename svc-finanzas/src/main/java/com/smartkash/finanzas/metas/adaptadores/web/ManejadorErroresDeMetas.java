package com.smartkash.finanzas.metas.adaptadores.web;

import com.smartkash.finanzas.metas.aplicacion.ClaveDeIdempotenciaReutilizada;
import com.smartkash.finanzas.metas.dominio.MetaNoEncontrada;
import com.smartkash.finanzas.metas.dominio.ReglaDeMetaIncumplida;
import com.smartkash.nucleo.web.errores.ErrorCampo;
import com.smartkash.nucleo.web.errores.Problemas;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.List;

/**
 * Traduce las excepciones de las metas a respuestas RFC 9457: una meta ajena o inexistente
 * responde 404; una regla incumplida, 400 con su código; una cabecera de idempotencia mal
 * formada, 400; y una clave reutilizada con otro contenido, 422.
 */
@RestControllerAdvice
@Order(Ordered.LOWEST_PRECEDENCE - 1)
class ManejadorErroresDeMetas {

    private static final String CODIGO_CLAVE_REUTILIZADA = "CLAVE_DE_IDEMPOTENCIA_REUTILIZADA";

    @ExceptionHandler(MetaNoEncontrada.class)
    ResponseEntity<ProblemDetail> noEncontrada(MetaNoEncontrada error) {
        return respuesta(HttpStatus.NOT_FOUND, Problemas.noEncontrado(error.getMessage()));
    }

    @ExceptionHandler(ReglaDeMetaIncumplida.class)
    ResponseEntity<ProblemDetail> reglaIncumplida(ReglaDeMetaIncumplida error) {
        return respuesta(HttpStatus.BAD_REQUEST, Problemas.reglaNegocio(error.getMessage(), error.motivo().name()));
    }

    @ExceptionHandler(ClaveDeIdempotenciaInvalida.class)
    ResponseEntity<ProblemDetail> claveInvalida(ClaveDeIdempotenciaInvalida error) {
        return respuesta(HttpStatus.BAD_REQUEST, Problemas.validacion("Revisa los campos indicados.",
                List.of(new ErrorCampo(MetasController.CABECERA_IDEMPOTENCIA, error.getMessage()))));
    }

    @ExceptionHandler(ClaveDeIdempotenciaReutilizada.class)
    ResponseEntity<ProblemDetail> claveReutilizada(ClaveDeIdempotenciaReutilizada error) {
        ProblemDetail problema = Problemas.idempotenciaReutilizada(error.getMessage(), CODIGO_CLAVE_REUTILIZADA);
        return respuesta(HttpStatusCode.valueOf(problema.getStatus()), problema);
    }

    private static ResponseEntity<ProblemDetail> respuesta(HttpStatusCode estado, ProblemDetail problema) {
        return ResponseEntity.status(estado).contentType(MediaType.APPLICATION_PROBLEM_JSON).body(problema);
    }
}
