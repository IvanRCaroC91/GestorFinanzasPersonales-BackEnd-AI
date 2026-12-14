package com.smartkash.asistente.clasificacion.puertos;

import com.smartkash.asistente.clasificacion.dominio.RespuestaDelProveedor;
import com.smartkash.asistente.clasificacion.dominio.SolicitudAlProveedor;

import java.util.Optional;

/** Proveedor de IA que elige una categoría candidata para un movimiento. */
public interface ProveedorDeClasificacion {

    /**
     * Clasifica una solicitud ya minimizada y depurada.
     *
     * @param solicitud datos mínimos del movimiento y candidatas
     * @return la categoría elegida y su confianza, o vacío si no encontró coincidencia
     */
    Optional<RespuestaDelProveedor> clasificar(SolicitudAlProveedor solicitud);
}
