package com.smartkash.asistente.resumenes.adaptadores.ia;

import com.smartkash.asistente.resumenes.dominio.FormatoDeCifras;
import com.smartkash.asistente.resumenes.dominio.HechosDelMes;
import com.smartkash.asistente.resumenes.dominio.PlantillaDeResumen;
import com.smartkash.asistente.resumenes.puertos.RedactorDeResumen;

/**
 * Redactor determinista que hace de IA sin salir del servicio: arma frases en lenguaje sencillo
 * con las cifras de los hechos, escritas con {@link FormatoDeCifras}.
 */
public final class RedactorSimulado implements RedactorDeResumen {

    @Override
    public String redactar(HechosDelMes hechos) {
        String mes = PlantillaDeResumen.nombreDelMes(hechos);
        if (hechos.ingresos().signum() == 0 && hechos.gastos().signum() == 0) {
            return "En " + mes + " no registraste ingresos ni gastos.";
        }
        StringBuilder texto = new StringBuilder("En ").append(mes)
                .append(" recibiste ").append(FormatoDeCifras.dinero(hechos.ingresos()))
                .append(" y gastaste ").append(FormatoDeCifras.dinero(hechos.gastos()))
                .append(", así que cerraste con un ")
                .append(hechos.balance().signum() < 0 ? "déficit" : "saldo a favor")
                .append(" de ").append(FormatoDeCifras.dinero(hechos.balance())).append('.');
        if (hechos.variacionGasto() != null && hechos.variacionGasto().signum() != 0) {
            texto.append(" Tu gasto ").append(hechos.variacionGasto().signum() > 0 ? "subió" : "bajó")
                    .append(' ').append(FormatoDeCifras.porcentaje(hechos.variacionGasto()))
                    .append(" % frente al promedio de los tres meses anteriores.");
        }
        if (hechos.categoriaConMasGasto() != null) {
            texto.append(" Donde más gastaste fue en ").append(hechos.categoriaConMasGasto().nombre())
                    .append(", con ").append(FormatoDeCifras.dinero(hechos.categoriaConMasGasto().total()))
                    .append('.');
        }
        HechosDelMes.SubidaDeCategoria subida = hechos.categoriaQueMasSubio();
        if (subida != null) {
            texto.append(" La categoría que más subió fue ").append(subida.nombre()).append(": gastaste ")
                    .append(FormatoDeCifras.dinero(subida.total())).append(", un ")
                    .append(FormatoDeCifras.porcentaje(subida.variacion()))
                    .append(" % por encima de su promedio de los tres meses anteriores (")
                    .append(FormatoDeCifras.dinero(subida.promedioTresMeses())).append(").");
        }
        return texto.toString();
    }
}
