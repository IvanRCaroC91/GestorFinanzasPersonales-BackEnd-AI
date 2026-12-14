package com.smartkash.finanzas.sugerencias.puertos;

import com.smartkash.finanzas.sugerencias.dominio.CategoriaCandidata;
import com.smartkash.finanzas.sugerencias.dominio.ConsultaDeSugerencia;
import com.smartkash.finanzas.sugerencias.dominio.RespuestaDelProveedor;

import java.util.List;
import java.util.Optional;

/** Puerto de salida para solicitar la clasificación de un movimiento al servicio de asistente. */
public interface ClasificadorDeIa {

    /**
     * Clasifica un movimiento usando el token del usuario autenticado.
     *
     * @param consulta   datos del movimiento
     * @param candidatas categorías del usuario del mismo tipo; al menos una
     * @param token      token Bearer del usuario para reenviar al asistente
     * @return la categoría elegida y su confianza, o vacío si el asistente devolvió {@code NINGUNA}
     */
    Optional<RespuestaDelProveedor> clasificar(ConsultaDeSugerencia consulta, List<CategoriaCandidata> candidatas,
                                             String token);
}
