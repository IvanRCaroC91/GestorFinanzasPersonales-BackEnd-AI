package com.smartkash.finanzas.cuentas.adaptadores.web;

import com.smartkash.finanzas.cuentas.dominio.ConflictoDeCuenta;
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
 * Convierte los conflictos de cuentas en la respuesta {@code 409} estándar del servicio.
 *
 * <p>Qué es {@code @RestControllerAdvice}: le dice a Spring que, cuando un controlador lance
 * una excepción, busque aquí un método que sepa convertirla en una respuesta.</p>
 *
 * <p>Qué responde: código 409, el error en formato RFC 9457 (estándar público para describir
 * errores de una API web) y, en la propiedad {@code codigo}, el motivo del conflicto, para que
 * la pantalla pueda reaccionar sin interpretar el texto. El mensaje es el que escribió el
 * dominio y no contiene datos de nadie.</p>
 *
 * <p>Por qué lleva {@code @Order}: Spring prueba los manejadores de uno en uno, por orden, y
 * usa el primero que sepa tratar la excepción. El manejador común atiende cualquier excepción y
 * la convertiría en un {@code 500}, y va en el último puesto. Un manejador sin {@code @Order}
 * también cae en ese último puesto, y entonces el desempate dependería del orden en que Spring
 * registró las clases. Con un puesto justo delante del común, este gana siempre, sin adelantar
 * al de autenticación, que va primero.</p>
 */
@RestControllerAdvice
@Order(Ordered.LOWEST_PRECEDENCE - 1)
class ManejadorErroresDeCuentas {

    /**
     * Responde {@code 409} con el error estándar.
     *
     * @param error el conflicto; su motivo se publica como código y su mensaje como explicación
     * @return la respuesta de conflicto
     */
    @ExceptionHandler(ConflictoDeCuenta.class)
    ResponseEntity<ProblemDetail> conflicto(ConflictoDeCuenta error) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(Problemas.conflicto(error.getMessage(), error.motivo().name()));
    }
}
