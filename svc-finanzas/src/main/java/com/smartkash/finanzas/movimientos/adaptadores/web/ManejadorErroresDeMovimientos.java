package com.smartkash.finanzas.movimientos.adaptadores.web;

import com.smartkash.finanzas.categorias.dominio.CategoriaNoEncontrada;
import com.smartkash.finanzas.movimientos.dominio.ComercioNoEncontrado;
import com.smartkash.finanzas.movimientos.dominio.ConflictoDeComercio;
import com.smartkash.finanzas.movimientos.dominio.ConflictoDeMovimiento;
import com.smartkash.finanzas.movimientos.dominio.MovimientoNoEncontrado;
import com.smartkash.finanzas.movimientos.dominio.ReglaDeMovimientoIncumplida;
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
 * Traduce las excepciones de movimientos y comercios a respuestas RFC 9457.
 * Los campos incoherentes entre sí responden 400 de validación; una regla incumplida, 400 con
 * su código; una versión desactualizada o un movimiento anulado, 409 con su código; un recurso
 * ajeno o inexistente, 404.
 */
@RestControllerAdvice
@Order(Ordered.LOWEST_PRECEDENCE - 1)
class ManejadorErroresDeMovimientos {

    @ExceptionHandler(SolicitudInvalida.class)
    ResponseEntity<ProblemDetail> solicitudInvalida(SolicitudInvalida error) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(Problemas.validacion(error.getMessage(), error.errores()));
    }

    @ExceptionHandler(ReglaDeMovimientoIncumplida.class)
    ResponseEntity<ProblemDetail> reglaIncumplida(ReglaDeMovimientoIncumplida error) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(Problemas.reglaNegocio(error.getMessage(), error.motivo().name()));
    }

    @ExceptionHandler(ConflictoDeComercio.class)
    ResponseEntity<ProblemDetail> conflicto(ConflictoDeComercio error) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(Problemas.conflicto(error.getMessage(), error.motivo().name()));
    }

    @ExceptionHandler(ConflictoDeMovimiento.class)
    ResponseEntity<ProblemDetail> conflicto(ConflictoDeMovimiento error) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(Problemas.conflicto(error.getMessage(), error.motivo().name()));
    }

    @ExceptionHandler({MovimientoNoEncontrado.class, ComercioNoEncontrado.class, CategoriaNoEncontrada.class})
    ResponseEntity<ProblemDetail> noEncontrado(RuntimeException error) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(Problemas.noEncontrado(error.getMessage()));
    }
}
