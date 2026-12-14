package com.smartkash.asistente.resumenes;

import com.smartkash.asistente.resumenes.dominio.GastoDeCategoria;
import com.smartkash.asistente.resumenes.dominio.MesDeEvolucion;
import com.smartkash.asistente.resumenes.puertos.LecturaDeFinanzas;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.IntStream;

/** Agregados de finanzas en memoria, para probar el resumen sin red. */
final class LecturaDeFinanzasFalsa implements LecturaDeFinanzas {

    private final Map<YearMonth, MesDeEvolucion> meses = new HashMap<>();
    private final Map<YearMonth, List<GastoDeCategoria>> gastos = new HashMap<>();
    private int consultas;

    /** Fija los ingresos y gastos efectivos de un mes. */
    void mes(YearMonth mes, String ingresos, String gastosDelMes) {
        meses.put(mes, new MesDeEvolucion(mes, new BigDecimal(ingresos), new BigDecimal(gastosDelMes)));
    }

    /** Añade el gasto de una categoría en un mes. */
    void gasto(YearMonth mes, UUID categoria, String nombre, String total) {
        gastos.computeIfAbsent(mes, clave -> new ArrayList<>())
                .add(new GastoDeCategoria(categoria, nombre, new BigDecimal(total)));
    }

    /** Número de lecturas recibidas. */
    int consultas() {
        return consultas;
    }

    @Override
    public List<MesDeEvolucion> ultimosMeses(YearMonth hasta, int cantidad) {
        consultas++;
        return IntStream.range(0, cantidad)
                .mapToObj(i -> hasta.minusMonths(cantidad - 1L - i))
                .map(mes -> meses.getOrDefault(mes, new MesDeEvolucion(mes, BigDecimal.ZERO, BigDecimal.ZERO)))
                .toList();
    }

    @Override
    public List<GastoDeCategoria> gastoPorCategoria(YearMonth mes) {
        consultas++;
        return gastos.getOrDefault(mes, List.of());
    }
}
