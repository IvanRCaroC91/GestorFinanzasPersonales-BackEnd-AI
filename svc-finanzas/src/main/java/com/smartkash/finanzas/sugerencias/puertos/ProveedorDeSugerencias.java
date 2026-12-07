package com.smartkash.finanzas.sugerencias.puertos;

import com.smartkash.finanzas.sugerencias.dominio.RespuestaDelProveedor;
import com.smartkash.finanzas.sugerencias.dominio.SolicitudAlProveedor;

import java.util.Optional;

/**
 * Puerto hacia el proveedor de IA que clasifica. Hoy lo implementa un proveedor simulado; uno real
 * sería otro adaptador con esta misma interfaz.
 */
public interface ProveedorDeSugerencias {

    /**
     * Pide al proveedor que elija una de las candidatas.
     *
     * @param solicitud carga mínima, ya depurada
     * @return la categoría elegida y su confianza, o vacío si no encontró ninguna adecuada
     * @throws RuntimeException si el proveedor falla; el caso de uso lo convierte en «sin sugerencia»
     */
    Optional<RespuestaDelProveedor> sugerir(SolicitudAlProveedor solicitud);
}
