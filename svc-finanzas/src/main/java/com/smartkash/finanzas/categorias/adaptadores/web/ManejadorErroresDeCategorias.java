package com.smartkash.finanzas.categorias.adaptadores.web;

import com.smartkash.finanzas.categorias.dominio.CategoriaNoEncontrada;
import com.smartkash.finanzas.categorias.dominio.ConflictoDeCategoria;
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
 * Traduce las excepciones del dominio de categorías a respuestas RFC 9457.
 * Conflictos de nombre, de versión o de categoría en uso responden 409; una categoría ajena o
 * inexistente, 404.
 */
@RestControllerAdvice
@Order(Ordered.LOWEST_PRECEDENCE - 1)
class ManejadorErroresDeCategorias {

    @ExceptionHandler(ConflictoDeCategoria.class)
    ResponseEntity<ProblemDetail> conflicto(ConflictoDeCategoria error) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(Problemas.conflicto(error.getMessage(), error.motivo().name()));
    }

    @ExceptionHandler(CategoriaNoEncontrada.class)
    ResponseEntity<ProblemDetail> noEncontrada(CategoriaNoEncontrada error) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(Problemas.noEncontrado(error.getMessage()));
    }
}