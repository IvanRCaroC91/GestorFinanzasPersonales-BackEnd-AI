package com.smartkash.finanzas.movimientos.aplicacion;

import com.smartkash.finanzas.movimientos.dominio.ReglaDeMovimientoIncumplida;
import com.smartkash.finanzas.movimientos.dominio.ReglaDeMovimientoIncumplida.Motivo;
import com.smartkash.finanzas.movimientos.puertos.FiltroDeMovimientos;
import com.smartkash.finanzas.movimientos.puertos.PaginaDeMovimientos;
import com.smartkash.finanzas.movimientos.puertos.RepositorioMovimientos;

import java.util.Objects;
import java.util.UUID;

/**
 * Caso de uso: buscar en el historial de movimientos, por páginas.
 */
public class BuscarMovimientos {

    public static final int TAMANO_MAXIMO = 100;

    private final RepositorioMovimientos movimientos;

    public BuscarMovimientos(RepositorioMovimientos movimientos) {
        this.movimientos = Objects.requireNonNull(movimientos, "El repositorio es obligatorio");
    }

    /**
     * @param pagina desde 0
     * @param tamano entre 1 y {@value #TAMANO_MAXIMO}
     * @throws ReglaDeMovimientoIncumplida si la fecha inicial es posterior a la final
     */
    public PaginaDeMovimientos buscar(UUID usuarioId, FiltroDeMovimientos filtro, int pagina, int tamano) {
        Objects.requireNonNull(usuarioId, "El usuario es obligatorio");
        Objects.requireNonNull(filtro, "El filtro es obligatorio");
        if (pagina < 0 || tamano < 1 || tamano > TAMANO_MAXIMO) {
            throw new IllegalArgumentException("Página o tamaño fuera de rango");
        }
        if (filtro.desde() != null && filtro.hasta() != null && filtro.desde().isAfter(filtro.hasta())) {
            throw new ReglaDeMovimientoIncumplida(Motivo.RANGO_DE_FECHAS_INVALIDO);
        }
        return movimientos.buscar(usuarioId, filtro, pagina, tamano);
    }
}
