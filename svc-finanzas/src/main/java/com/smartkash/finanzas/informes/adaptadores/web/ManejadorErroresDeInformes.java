package com.smartkash.finanzas.informes.adaptadores.web;

import com.smartkash.finanzas.categorias.dominio.CategoriaNoEncontrada;
import com.smartkash.nucleo.web.errores.Problemas;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Traduce las excepciones de los informes a respuestas RFC 9457: una categoría ajena o
 * inexistente responde 404, sin decir cuál de los dos casos es.
 */
@RestControllerAdvice
@Order(Ordered.LOWEST_PRECEDENCE - 1)
class ManejadorErroresDeInformes {

    @ExceptionHandler(CategoriaNoEncontrada.class)
    ResponseEntity<ProblemDetail> noEncontrada(CategoriaNoEncontrada error) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(Problemas.noEncontrado(error.getMessage()));
    }
}
