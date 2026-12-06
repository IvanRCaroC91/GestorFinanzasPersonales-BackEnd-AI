package com.smartkash.finanzas.movimientos.aplicacion;

import com.smartkash.finanzas.movimientos.puertos.RepositorioComercios;
import com.smartkash.finanzas.movimientos.puertos.RepositorioMovimientos;
import com.smartkash.finanzas.movimientos.puertos.TotalDelMes;

import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Caso de uso: listar los comercios del usuario con lo que gastó en cada uno durante un mes.
 * Un comercio sin compras en ese mes aparece con total cero.
 */
public class ConsultarComerciosDelMes {

    private final ConsultarComercios consultarComercios;
    private final RepositorioMovimientos movimientos;

    public ConsultarComerciosDelMes(RepositorioComercios comercios, RepositorioMovimientos movimientos) {
        this.consultarComercios = new ConsultarComercios(comercios);
        this.movimientos = Objects.requireNonNull(movimientos, "El repositorio de movimientos es obligatorio");
    }

    /**
     * @param texto opcional; filtra por nombre sin distinguir mayúsculas
     * @return los comercios ordenados por nombre, cada uno con su total del mes
     */
    public List<ComercioDelMes> consultar(UUID usuarioId, String texto, YearMonth mes) {
        Objects.requireNonNull(mes, "El mes es obligatorio");
        Map<UUID, TotalDelMes> totales = movimientos.totalesPorComercio(usuarioId, mes);
        return consultarComercios.consultar(usuarioId, texto).stream()
                .map(comercio -> new ComercioDelMes(comercio, totales.getOrDefault(comercio.id(), TotalDelMes.CERO)))
                .toList();
    }
}
