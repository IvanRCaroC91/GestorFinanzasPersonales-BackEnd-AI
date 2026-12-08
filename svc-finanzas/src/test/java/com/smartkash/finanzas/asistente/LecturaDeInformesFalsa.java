package com.smartkash.finanzas.asistente;

import com.smartkash.finanzas.informes.dominio.CifrasDelMes;
import com.smartkash.finanzas.informes.dominio.EjecucionDelMes;
import com.smartkash.finanzas.informes.dominio.GastoDeCategoria;
import com.smartkash.finanzas.informes.dominio.LineaDeCategoria;
import com.smartkash.finanzas.informes.dominio.MesDeEvolucion;
import com.smartkash.finanzas.informes.puertos.LecturaDeInformes;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Lecturas de informes en memoria, de un solo usuario, para probar el resumen sin base de datos. */
final class LecturaDeInformesFalsa implements LecturaDeInformes {

    private final Map<YearMonth, MesDeEvolucion> meses = new HashMap<>();
    private final Map<YearMonth, List<GastoDeCategoria>> gastos = new HashMap<>();

    /** Fija los ingresos y gastos efectivos de un mes. */
    void mes(YearMonth mes, String ingresos, String gastosDelMes) {
        meses.put(mes, new MesDeEvolucion(mes, new BigDecimal(ingresos), new BigDecimal(gastosDelMes), false));
    }

    /** Añade el gasto de una categoría en un mes. */
    void gasto(YearMonth mes, UUID categoria, String nombre, String total) {
        gastos.computeIfAbsent(mes, clave -> new ArrayList<>())
                .add(new GastoDeCategoria(categoria, nombre, null, null, new BigDecimal(total), 1, null));
    }

    @Override
    public List<MesDeEvolucion> evolucion(UUID usuarioId, YearMonth desde, YearMonth hasta) {
        List<MesDeEvolucion> resultado = new ArrayList<>();
        for (YearMonth mes = desde; !mes.isAfter(hasta); mes = mes.plusMonths(1)) {
            resultado.add(meses.getOrDefault(mes, new MesDeEvolucion(mes, BigDecimal.ZERO, BigDecimal.ZERO, true)));
        }
        return resultado;
    }

    @Override
    public List<GastoDeCategoria> gastoPorCategoria(UUID usuarioId, YearMonth mes, boolean incluirVacias) {
        return gastos.getOrDefault(mes, List.of());
    }

    @Override
    public EjecucionDelMes ejecucionDelMes(UUID usuarioId, YearMonth mes) {
        throw new UnsupportedOperationException();
    }

    @Override
    public List<LineaDeCategoria> lineasDeCategoria(UUID usuarioId, UUID categoriaId, YearMonth mes) {
        throw new UnsupportedOperationException();
    }

    @Override
    public CifrasDelMes cifrasDelMes(UUID usuarioId, YearMonth mes) {
        throw new UnsupportedOperationException();
    }
}
