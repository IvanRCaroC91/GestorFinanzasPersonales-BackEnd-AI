package com.smartkash.asistente.resumenes.dominio;

import java.time.format.TextStyle;
import java.util.Locale;

/**
 * Texto fijo del resumen, sin IA. Se usa cuando el texto del redactor no se puede obtener o no
 * pasa la comprobación de cifras.
 */
public final class PlantillaDeResumen {

    private static final Locale ESPANOL = Locale.of("es", "CO");

    private PlantillaDeResumen() {
    }

    /** Escribe los hechos uno por línea, con las cifras en el formato común. */
    public static String redactar(HechosDelMes hechos) {
        StringBuilder texto = new StringBuilder()
                .append("Resumen de ").append(nombreDelMes(hechos)).append(".\n")
                .append("Ingresos: ").append(FormatoDeCifras.dinero(hechos.ingresos())).append(".\n")
                .append("Gastos: ").append(FormatoDeCifras.dinero(hechos.gastos())).append(".\n")
                .append("Balance: ").append(hechos.balance().signum() < 0 ? "-" : "")
                .append(FormatoDeCifras.dinero(hechos.balance())).append(".\n")
                .append("Gasto frente al promedio de los tres meses anteriores: ");
        if (hechos.variacionGasto() == null) {
            texto.append("sin datos suficientes.\n");
        } else {
            texto.append(hechos.variacionGasto().signum() < 0 ? "-" : "+")
                    .append(FormatoDeCifras.porcentaje(hechos.variacionGasto())).append(" %.\n");
        }
        HechosDelMes.CategoriaDestacada mayor = hechos.categoriaConMasGasto();
        texto.append("Categoría con más gasto: ").append(mayor == null ? "ninguna"
                : mayor.nombre() + " (" + FormatoDeCifras.dinero(mayor.total()) + ")").append(".\n");
        HechosDelMes.SubidaDeCategoria subida = hechos.categoriaQueMasSubio();
        texto.append("Categoría que más subió: ").append(subida == null ? "ninguna"
                : subida.nombre() + ", " + FormatoDeCifras.dinero(subida.total()) + ", un "
                        + FormatoDeCifras.porcentaje(subida.variacion()) + " % sobre su promedio de "
                        + FormatoDeCifras.dinero(subida.promedioTresMeses())).append(".");
        return texto.toString();
    }

    /** Nombre del mes y año en español, por ejemplo «noviembre de 2026». */
    public static String nombreDelMes(HechosDelMes hechos) {
        return hechos.mes().getMonth().getDisplayName(TextStyle.FULL, ESPANOL) + " de " + hechos.mes().getYear();
    }
}
