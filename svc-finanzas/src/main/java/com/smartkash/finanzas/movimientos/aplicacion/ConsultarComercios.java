package com.smartkash.finanzas.movimientos.aplicacion;

import com.smartkash.finanzas.movimientos.dominio.Comercio;
import com.smartkash.finanzas.movimientos.puertos.RepositorioComercios;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Caso de uso: listar los comercios del usuario con su categoría por defecto.
 */
public class ConsultarComercios {

    private final RepositorioComercios comercios;

    public ConsultarComercios(RepositorioComercios comercios) {
        this.comercios = Objects.requireNonNull(comercios, "El repositorio es obligatorio");
    }

    /**
     * @param texto opcional; filtra por nombre sin distinguir mayúsculas
     * @return los comercios ordenados por nombre
     */
    public List<Comercio> consultar(UUID usuarioId, String texto) {
        Objects.requireNonNull(usuarioId, "El usuario es obligatorio");
        String filtro = texto == null || texto.isBlank() ? null : texto.strip();
        return comercios.listar(usuarioId, filtro).stream()
                .sorted(Comparator.comparing(Comercio::nombre, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }
}
