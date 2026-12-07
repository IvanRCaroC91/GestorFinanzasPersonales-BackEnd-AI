package com.smartkash.finanzas.sugerencias.adaptadores.web;

import com.smartkash.finanzas.sugerencias.dominio.LoteDeSugerenciasInvalido;
import com.smartkash.nucleo.web.errores.ErrorCampo;
import com.smartkash.nucleo.web.errores.Problemas;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.List;

/**
 * Traduce las excepciones de las sugerencias a respuestas RFC 9457. Un lote vacío o de más de 50
 * elementos que llegue al caso de uso responde 400 de validación sobre el campo {@code elementos}.
 * Los fallos del proveedor nunca llegan aquí: el caso de uso los convierte en «sin sugerencia».
 */
@RestControllerAdvice
@Order(Ordered.LOWEST_PRECEDENCE - 1)
class ManejadorErroresDeSugerencias {

    @ExceptionHandler(LoteDeSugerenciasInvalido.class)
    ResponseEntity<ProblemDetail> loteInvalido(LoteDeSugerenciasInvalido error) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(Problemas.validacion("Revisa los campos indicados.",
                        List.of(new ErrorCampo("elementos", error.getMessage()))));
    }
}
