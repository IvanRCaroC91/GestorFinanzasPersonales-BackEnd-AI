package com.smartkash.finanzas.presupuestos.adaptadores.web;

import com.smartkash.finanzas.categorias.dominio.CategoriaNoEncontrada;
import com.smartkash.finanzas.presupuestos.dominio.CategoriaNoEsDeGasto;
import com.smartkash.finanzas.presupuestos.dominio.ConflictoDePresupuesto;
import com.smartkash.finanzas.presupuestos.dominio.MesesDeCopiaIguales;
import com.smartkash.finanzas.presupuestos.dominio.PresupuestoNoEncontrado;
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
 * Traduce las excepciones del dominio de presupuestos a respuestas RFC 9457.
 * Duplicados y versiones desactualizadas responden 409; presupuestos o categorías ajenos o
 * inexistentes, 404; una categoría de ingreso o una copia de un mes sobre sí mismo, 400.
 */
@RestControllerAdvice
@Order(Ordered.LOWEST_PRECEDENCE - 1)
class ManejadorErroresDePresupuestos {

    private static final String CODIGO_CATEGORIA_NO_ES_DE_GASTO = "CATEGORIA_NO_ES_DE_GASTO";
    private static final String CODIGO_MESES_DE_COPIA_IGUALES = "MESES_DE_COPIA_IGUALES";

    @ExceptionHandler(MesesDeCopiaIguales.class)
    ResponseEntity<ProblemDetail> mesesDeCopiaIguales(MesesDeCopiaIguales error) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(Problemas.reglaNegocio(error.getMessage(), CODIGO_MESES_DE_COPIA_IGUALES));
    }

    @ExceptionHandler(ConflictoDePresupuesto.class)
    ResponseEntity<ProblemDetail> conflicto(ConflictoDePresupuesto error) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(Problemas.conflicto(error.getMessage(), error.motivo().name()));
    }

    @ExceptionHandler({PresupuestoNoEncontrado.class, CategoriaNoEncontrada.class})
    ResponseEntity<ProblemDetail> noEncontrado(RuntimeException error) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(Problemas.noEncontrado(error.getMessage()));
    }

    @ExceptionHandler(CategoriaNoEsDeGasto.class)
    ResponseEntity<ProblemDetail> categoriaNoEsDeGasto(CategoriaNoEsDeGasto error) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(Problemas.reglaNegocio(error.getMessage(), CODIGO_CATEGORIA_NO_ES_DE_GASTO));
    }
}
